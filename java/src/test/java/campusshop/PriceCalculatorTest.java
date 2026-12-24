package campusshop;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PriceCalculatorTest {

    private final PriceCalculator calc = new PriceCalculator();

    @ParameterizedTest(name = "原价 {0} 元，期望 {1} 元")
    @CsvSource({
            "0.00, 0.00",
            "50.00, 50.00",
            "99.99, 99.99",
            "100.00, 90.00",
            "100.01, 90.01",
            "120.00, 110.00"
    })
    void applyDiscount_validTotal_returnsExpectedAmount(String total, String expected) {
        BigDecimal result = calc.applyDiscount(new BigDecimal(total));

        assertThat(result).isEqualByComparingTo(new BigDecimal(expected));
    }
}
