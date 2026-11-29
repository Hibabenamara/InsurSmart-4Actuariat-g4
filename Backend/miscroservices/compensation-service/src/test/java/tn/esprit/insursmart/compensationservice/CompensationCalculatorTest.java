package tn.esprit.insursmart.compensationservice;

import org.junit.jupiter.api.Test;
import tn.esprit.insursmart.compensationservice.client.GuaranteeView;
import tn.esprit.insursmart.compensationservice.exception.BadRequestException;
import tn.esprit.insursmart.compensationservice.service.CompensationCalculator;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regle : approvedAmount = min(max(0, reclame - franchise), plafond), meilleure garantie retenue. */
class CompensationCalculatorTest {

    private final CompensationCalculator calculator = new CompensationCalculator();

    private static GuaranteeView g(long id, String name, String limit, String deductible) {
        return new GuaranteeView(id, name, new BigDecimal(limit), new BigDecimal(deductible));
    }

    /** Garanties AUTO creees par le DataInitializer de contract-service. */
    private static final List<GuaranteeView> AUTO = List.of(
            g(1, "Dommages collision", "5000.00", "200.00"),
            g(2, "Vol et incendie", "15000.00", "500.00"));

    @Test
    void dossierExample_1800Claimed_gives1600WithCollisionGuarantee() {
        CompensationCalculator.Result r = calculator.calculate(new BigDecimal("1800.00"), AUTO);

        assertThat(r.approvedAmount()).isEqualByComparingTo("1600.00");
        assertThat(r.deductible()).isEqualByComparingTo("200.00");
        assertThat(r.ceiling()).isEqualByComparingTo("5000.00");
        assertThat(r.eligibleAmount()).isEqualByComparingTo("1600.00");
        assertThat(r.guarantee().name()).isEqualTo("Dommages collision");
        assertThat(r.rule()).contains("Dommages collision").contains("= 1600.00");
    }

    @Test
    void ceilingIsApplied_andBestGuaranteeWins() {
        // collision : min(19800, 5000) = 5000 ; vol : min(19500, 15000) = 15000 -> vol retenu
        CompensationCalculator.Result r = calculator.calculate(new BigDecimal("20000"), AUTO);

        assertThat(r.approvedAmount()).isEqualByComparingTo("15000.00");
        assertThat(r.guarantee().name()).isEqualTo("Vol et incendie");
        assertThat(r.eligibleAmount()).isEqualByComparingTo("19500.00");
    }

    @Test
    void claimBelowDeductible_givesZero() {
        CompensationCalculator.Result r = calculator.calculate(new BigDecimal("150.00"), AUTO);

        assertThat(r.approvedAmount()).isEqualByComparingTo("0.00");
        assertThat(r.eligibleAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void tie_prefersLowestDeductibleThenLowestId() {
        List<GuaranteeView> tied = List.of(
                g(3, "B", "100.00", "50.00"),
                g(2, "A", "100.00", "10.00"),
                g(1, "C", "100.00", "10.00"));
        // les trois donnent 100 (plafond) : franchise 10 prioritaire, puis id 1
        CompensationCalculator.Result r = calculator.calculate(new BigDecimal("1000"), tied);

        assertThat(r.guarantee().id()).isEqualTo(1L);
    }

    @Test
    void amountsAreRoundedToCents() {
        CompensationCalculator.Result r = calculator.calculate(new BigDecimal("1000.005"),
                List.of(g(1, "G", "5000", "0.004")));

        assertThat(r.claimedAmount()).isEqualByComparingTo("1000.01");
        assertThat(r.approvedAmount()).isEqualByComparingTo("1000.01");
        assertThat(r.approvedAmount().scale()).isEqualTo(2);
    }

    @Test
    void incompleteGuaranteesAreSkipped() {
        CompensationCalculator.Result r = calculator.calculate(new BigDecimal("1000"),
                Arrays.asList(null, new GuaranteeView(9L, "Sans plafond", null, BigDecimal.ONE), g(1, "Ok", "800", "100")));

        assertThat(r.guarantee().name()).isEqualTo("Ok");
        assertThat(r.approvedAmount()).isEqualByComparingTo("800.00");
    }

    @Test
    void noUsableGuarantee_isRejected() {
        assertThatThrownBy(() -> calculator.calculate(BigDecimal.TEN, List.of()))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> calculator.calculate(BigDecimal.TEN, null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void negativeOrMissingClaimedAmount_isRejected() {
        assertThatThrownBy(() -> calculator.calculate(new BigDecimal("-1"), AUTO))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> calculator.calculate(null, AUTO))
                .isInstanceOf(BadRequestException.class);
    }
}
