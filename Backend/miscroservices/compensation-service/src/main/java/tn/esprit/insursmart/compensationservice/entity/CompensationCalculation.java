package tn.esprit.insursmart.compensationservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Trace d'un calcul d'indemnisation (audit). Un calcul est ajoute a la creation,
 * puis a chaque recalcul demande par un agent : les anciens ne sont jamais modifies.
 */
@Entity
@Table(name = "compensation_calculations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompensationCalculation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Regle appliquee, lisible par un humain (garantie retenue et formule). */
    @Column(nullable = false, length = 1000)
    private String rule;

    /** Montant apres franchise, avant plafond : max(0, reclame - franchise). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal eligibleAmount;

    /** Franchise appliquee. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal deductibleApplied;

    /** Plafond applique. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal ceilingApplied;

    /** Montant accorde : min(eligibleAmount, ceilingApplied). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal result;

    @Column(nullable = false)
    private LocalDateTime computedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compensation_id", nullable = false)
    private Compensation compensation;
}
