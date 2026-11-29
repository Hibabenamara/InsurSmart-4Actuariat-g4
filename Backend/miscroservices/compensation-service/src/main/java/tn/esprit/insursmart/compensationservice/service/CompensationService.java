package tn.esprit.insursmart.compensationservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.insursmart.compensationservice.client.ContractView;
import tn.esprit.insursmart.compensationservice.config.Roles;
import tn.esprit.insursmart.compensationservice.dto.CalculationResponse;
import tn.esprit.insursmart.compensationservice.dto.CompensationResponse;
import tn.esprit.insursmart.compensationservice.dto.StatusUpdateRequest;
import tn.esprit.insursmart.compensationservice.entity.Compensation;
import tn.esprit.insursmart.compensationservice.entity.CompensationCalculation;
import tn.esprit.insursmart.compensationservice.entity.CompensationStatus;
import tn.esprit.insursmart.compensationservice.exception.BadRequestException;
import tn.esprit.insursmart.compensationservice.exception.ConflictException;
import tn.esprit.insursmart.compensationservice.exception.ResourceNotFoundException;
import tn.esprit.insursmart.compensationservice.mapper.CompensationMapper;
import tn.esprit.insursmart.compensationservice.messaging.ClaimApprovedPayload;
import tn.esprit.insursmart.compensationservice.messaging.CompensationEventPayload;
import tn.esprit.insursmart.compensationservice.messaging.MessagingNames;
import tn.esprit.insursmart.compensationservice.messaging.OutboundEvent;
import tn.esprit.insursmart.compensationservice.repository.CompensationCalculationRepository;
import tn.esprit.insursmart.compensationservice.repository.CompensationRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompensationService {

    private final CompensationRepository compensationRepository;
    private final CompensationCalculationRepository calculationRepository;
    private final ContractGateway contractGateway;
    private final CompensationCalculator calculator;
    private final ApplicationEventPublisher events;

    // ---------------------------------------------------------------- creation (claim.approved)

    /**
     * Cree l'indemnisation d'un sinistre accepte : lit les garanties du contrat (S3), calcule,
     * enregistre le calcul pour l'audit, puis annonce compensation.created apres le commit.
     *
     * @return vide si ce sinistre est deja indemnise (message livre deux fois : idempotence)
     * @throws tn.esprit.insursmart.compensationservice.exception.ServiceUnavailableException
     *         si contract-service ne repond pas : le message sera rejoue plus tard
     */
    @Transactional
    public Optional<CompensationResponse> createFromApprovedClaim(ClaimApprovedPayload claim) {
        if (compensationRepository.existsByClaimId(claim.claimId())) {
            log.info("Sinistre {} deja indemnise : claim.approved ignore (idempotence)", claim.claimId());
            return Optional.empty();
        }
        ContractView contract = contractGateway.getContract(claim.contractId());
        if (contract.userId() != null && !contract.userId().equals(claim.userId())) {
            log.warn("Sinistre {} : userId {} different du titulaire du contrat {} ({})",
                    claim.claimId(), claim.userId(), claim.contractId(), contract.userId());
        }
        CompensationCalculator.Result result = calculator.calculate(claim.estimatedDamage(), contract.guaranteesOrEmpty());

        LocalDateTime now = LocalDateTime.now();
        Compensation compensation = Compensation.builder()
                .claimId(claim.claimId())
                .userId(claim.userId())
                .contractId(claim.contractId())
                .calculatedAt(now)
                .build();
        applyResult(compensation, result, now);

        // saveAndFlush : un doublon concurrent (meme claimId) echoue ici, sur la contrainte d'unicite
        Compensation saved = compensationRepository.saveAndFlush(compensation);
        events.publishEvent(new OutboundEvent(MessagingNames.COMPENSATION_CREATED, CompensationEventPayload.from(saved)));
        log.info("Indemnisation {} creee pour le sinistre {} : {}", saved.getId(), saved.getClaimId(),
                saved.getApprovedAmount());
        return Optional.of(CompensationMapper.toResponse(saved));
    }

    // ---------------------------------------------------------------- consultation

    @Transactional(readOnly = true)
    public CompensationResponse getById(Long id, String requesterId, String role) {
        Compensation c = find(id);
        Roles.requireOwnerOrStaff(c.getUserId(), requesterId, role);
        return CompensationMapper.toResponse(c);
    }

    @Transactional(readOnly = true)
    public CompensationResponse getByClaimId(Long claimId, String requesterId, String role) {
        Compensation c = compensationRepository.findByClaimId(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucune indemnisation pour le sinistre " + claimId));
        Roles.requireOwnerOrStaff(c.getUserId(), requesterId, role);
        return CompensationMapper.toResponse(c);
    }

    @Transactional(readOnly = true)
    public List<CompensationResponse> listForUser(String userId, String requesterId, String role) {
        Roles.requireOwnerOrStaff(userId, requesterId, role);
        return compensationRepository.findByUserIdOrderByCalculatedAtDesc(userId).stream()
                .map(CompensationMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CompensationResponse> list(CompensationStatus status, String role) {
        Roles.require(role, Roles.AGENT, Roles.ADMIN);
        List<Compensation> list = status == null
                ? compensationRepository.findAllByOrderByCalculatedAtDesc()
                : compensationRepository.findByStatusOrderByCalculatedAtDesc(status);
        return list.stream().map(CompensationMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CalculationResponse> calculations(Long id, String role) {
        Roles.require(role, Roles.AGENT, Roles.ADMIN);
        find(id);
        return calculationRepository.findByCompensationIdOrderByComputedAtAscIdAsc(id).stream()
                .map(CompensationMapper::toResponse).toList();
    }

    // ---------------------------------------------------------------- agent : recalcul et statut

    /** Relance le calcul (S3) tant que l'indemnisation n'est pas validee ; ajoute une ligne d'audit. */
    @Transactional
    public CompensationResponse recalculate(Long id, String role) {
        Roles.require(role, Roles.AGENT);
        Compensation c = find(id);
        if (c.getStatus() != CompensationStatus.CALCULATED) {
            throw new ConflictException("Recalcul impossible : l'indemnisation " + id + " est " + c.getStatus()
                    + " (seul le statut CALCULATED peut etre recalcule)");
        }
        ContractView contract = contractGateway.getContract(c.getContractId());
        CompensationCalculator.Result result = calculator.calculate(c.getClaimedAmount(), contract.guaranteesOrEmpty());
        applyResult(c, result, LocalDateTime.now());
        return CompensationMapper.toResponse(compensationRepository.saveAndFlush(c));
    }

    /**
     * CALCULATED -> APPROVED -> PAID (paiement simule), ou CANCELLED depuis CALCULATED / APPROVED.
     * Le passage a PAID publie compensation.paid : claim-service passe alors le sinistre a PAID.
     */
    @Transactional
    public CompensationResponse updateStatus(Long id, StatusUpdateRequest request, String role) {
        Roles.require(role, Roles.AGENT);
        Compensation c = find(id);
        CompensationStatus target = request.status();
        if (c.getStatus() == target) {
            throw new ConflictException("L'indemnisation " + id + " est deja " + target);
        }
        if (!c.getStatus().canMoveTo(target)) {
            throw new ConflictException("Transition interdite : " + c.getStatus() + " -> " + target);
        }
        boolean blankReason = request.reason() == null || request.reason().isBlank();
        if (target == CompensationStatus.CANCELLED && blankReason) {
            throw new BadRequestException("reason est obligatoire pour annuler une indemnisation");
        }

        c.setStatus(target);
        c.setStatusReason(blankReason ? null : request.reason().trim());
        if (target == CompensationStatus.PAID) {
            c.setPaidAt(LocalDateTime.now());
        }
        Compensation saved = compensationRepository.saveAndFlush(c);
        if (target == CompensationStatus.PAID) {
            events.publishEvent(new OutboundEvent(MessagingNames.COMPENSATION_PAID, CompensationEventPayload.from(saved)));
        }
        return CompensationMapper.toResponse(saved);
    }

    // ---------------------------------------------------------------- helpers

    private void applyResult(Compensation c, CompensationCalculator.Result result, LocalDateTime now) {
        c.setClaimedAmount(result.claimedAmount());
        c.setDeductible(result.deductible());
        c.setCoverageLimit(result.ceiling());
        c.setApprovedAmount(result.approvedAmount());
        c.setCalculatedAt(now);
        c.addCalculation(CompensationCalculation.builder()
                .rule(result.rule())
                .eligibleAmount(result.eligibleAmount())
                .deductibleApplied(result.deductible())
                .ceilingApplied(result.ceiling())
                .result(result.approvedAmount())
                .computedAt(now)
                .build());
    }

    private Compensation find(Long id) {
        return compensationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Indemnisation " + id + " introuvable"));
    }
}
