package tn.esprit.insursmart.compensationservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Indemnisation d'un sinistre.
 * <p>
 * claimId, userId et contractId sont de simples identifiants venant d'autres services :
 * aucune cle etrangere hors de compensation_db. La contrainte d'unicite sur claim_id garantit
 * une seule indemnisation par sinistre, meme si claim.approved est livre deux fois.
 */
@Entity
@Table(name = "compensations",
        uniqueConstraints = @UniqueConstraint(name = "uk_compensations_claim", columnNames = "claim_id"),
        indexes = {
                @Index(name = "idx_compensations_user", columnList = "user_id"),
                @Index(name = "idx_compensations_status", columnList = "status")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Compensation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Sinistre indemnise (claim-service). */
    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    /** Assure, sub Keycloak. */
    @Column(name = "user_id", nullable = false)
    private String userId;

    /** Contrat couvrant le sinistre (contract-service). */
    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    /** Montant reclame (estimatedDamage du sinistre). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal claimedAmount;

    /** Franchise de la garantie retenue. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal deductible;

    /** Plafond de la garantie retenue. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal coverageLimit;

    /** min(max(0, claimedAmount - deductible), coverageLimit). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal approvedAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CompensationStatus status = CompensationStatus.CALCULATED;

    /** Motif du dernier changement de statut (annulation notamment). */
    @Column(length = 1000)
    private String statusReason;

    /** Date du dernier calcul. */
    @Column(nullable = false)
    private LocalDateTime calculatedAt;

    private LocalDateTime paidAt;

    /** Historique des calculs (audit), du plus ancien au plus recent. */
    @OneToMany(mappedBy = "compensation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("computedAt ASC, id ASC")
    @Builder.Default
    private List<CompensationCalculation> calculations = new ArrayList<>();

    /** Version JPA : deux agents ne peuvent pas modifier la meme indemnisation en meme temps. */
    @Version
    private Long version;

    public void addCalculation(CompensationCalculation calculation) {
        calculation.setCompensation(this);
        calculations.add(calculation);
    }
}
