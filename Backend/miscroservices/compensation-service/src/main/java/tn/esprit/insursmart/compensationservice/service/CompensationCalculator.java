package tn.esprit.insursmart.compensationservice.service;

import org.springframework.stereotype.Component;
import tn.esprit.insursmart.compensationservice.client.GuaranteeView;
import tn.esprit.insursmart.compensationservice.exception.BadRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Regle de calcul de l'indemnisation (regle de demonstration du dossier) :
 * <pre>approvedAmount = min( max(0, montant reclame - franchise), plafond )</pre>
 * Un contrat couvre plusieurs garanties (ex. AUTO : collision, vol et incendie) et un sinistre
 * ne precise pas laquelle s'applique. La regle est donc appliquee a chaque garantie du contrat
 * et la plus favorable a l'assure est retenue (a egalite : la plus petite franchise, puis le plus petit id).
 */
@Component
public class CompensationCalculator {

    private static final int SCALE = 2;

    /** Resultat d'un calcul, pret a etre enregistre dans CompensationCalculation. */
    public record Result(GuaranteeView guarantee, BigDecimal claimedAmount, BigDecimal eligibleAmount,
                         BigDecimal deductible, BigDecimal ceiling, BigDecimal approvedAmount, String rule) {
    }

    public Result calculate(BigDecimal claimedAmount, List<GuaranteeView> guarantees) {
        if (claimedAmount == null || claimedAmount.signum() < 0) {
            throw new BadRequestException("Le montant reclame doit etre positif ou nul");
        }
        BigDecimal claimed = money(claimedAmount);

        List<Result> candidates = guarantees == null ? List.of() : guarantees.stream()
                .filter(Objects::nonNull)
                .filter(g -> g.deductible() != null && g.coverageLimit() != null)
                .map(g -> apply(claimed, g))
                .toList();
        if (candidates.isEmpty()) {
            throw new BadRequestException("Le contrat n'a aucune garantie exploitable (franchise et plafond)");
        }

        Result best = candidates.stream()
                .max(Comparator.comparing(Result::approvedAmount)
                        .thenComparing(Result::deductible, Comparator.reverseOrder())
                        .thenComparing(r -> r.guarantee().id() == null ? Long.MAX_VALUE : r.guarantee().id(),
                                Comparator.reverseOrder()))
                .orElseThrow();

        String rule = "Meilleure garantie parmi " + candidates.size() + " : '" + best.guarantee().name() + "' ; "
                + "min(max(0, " + claimed + " - " + best.deductible() + "), " + best.ceiling() + ") = "
                + best.approvedAmount();
        return new Result(best.guarantee(), claimed, best.eligibleAmount(), best.deductible(), best.ceiling(),
                best.approvedAmount(), rule);
    }

    private Result apply(BigDecimal claimed, GuaranteeView g) {
        BigDecimal deductible = money(g.deductible());
        BigDecimal ceiling = money(g.coverageLimit());
        BigDecimal eligible = claimed.subtract(deductible).max(BigDecimal.ZERO.setScale(SCALE));
        BigDecimal approved = eligible.min(ceiling);
        return new Result(g, claimed, eligible, deductible, ceiling, approved, null);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
