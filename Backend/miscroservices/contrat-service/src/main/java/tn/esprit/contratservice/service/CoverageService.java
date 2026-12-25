package tn.esprit.contratservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.contratservice.dto.ContractResponse;
import tn.esprit.contratservice.dto.EligibilityResponse;
import tn.esprit.contratservice.entity.Contract;
import tn.esprit.contratservice.entity.ContractStatus;
import tn.esprit.contratservice.exception.ResourceNotFoundException;
import tn.esprit.contratservice.mapper.ContractMapper;
import tn.esprit.contratservice.repository.ContractRepository;

import java.time.LocalDate;

/** Regles de couverture utilisees par les autres microservices (S2, S3). */
@Service
@RequiredArgsConstructor
public class CoverageService {

    private final ContractRepository contractRepository;

    /** S2 (claim-service) : le contrat couvre-t-il ce client a cette date ? */
    @Transactional(readOnly = true)
    public EligibilityResponse eligibility(Long contractId, String userId, LocalDate incidentDate) {
        Contract c = find(contractId);
        if (userId != null && !userId.isBlank() && !c.getUserId().equals(userId)) {
            return new EligibilityResponse(contractId, false, "Le contrat n'appartient pas a ce client");
        }
        if (c.getStatus() != ContractStatus.ACTIVE) {
            return new EligibilityResponse(contractId, false, "Contrat non actif (" + c.getStatus() + ")");
        }
        LocalDate date = incidentDate != null ? incidentDate : LocalDate.now();
        if (!c.covers(date)) {
            return new EligibilityResponse(contractId, false,
                    "Date " + date + " hors periode de couverture (" + c.getStartDate() + " -> " + c.getEndDate() + ")");
        }
        return new EligibilityResponse(contractId, true, "Contrat eligible");
    }

    /** S3 (compensation-service) : contrat avec ses garanties (franchise et plafond). */
    @Transactional(readOnly = true)
    public ContractResponse coverage(Long contractId) {
        return ContractMapper.toResponse(find(contractId));
    }

    private Contract find(Long id) {
        return contractRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat " + id + " introuvable"));
    }
}