package campusshop;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CouponServiceTest {

    private final CouponService couponService = new CouponService();

    @ParameterizedTest(name = "[{index}] 截止日偏移={0}天, 金额={1}, 门槛={2}, 面额={3}, 已使用={4} => 可用={5}")
    @CsvSource({
            "-1,100.00,100.00,10.00,false,false",
            "0,100.00,100.00,10.00,false,true",
            "1,100.00,100.00,10.00,false,true",
            "1,99.99,100.00,10.00,false,false",
            "1,100.01,100.00,10.00,false,true",
            "1,100.00,100.00,10.00,true,false",
            "-1,99.99,100.00,10.00,false,false",
            "-1,100.00,100.00,10.00,true,false",
            "-1,99.99,100.00,10.00,true,false",
            "1,99.99,100.00,10.00,true,false",
            "0,99.99,100.00,10.00,false,false",
            "0,100.00,100.00,10.00,true,false",
            "1,50.00,50.00,5.00,false,true",
            "1,49.99,50.00,5.00,false,false",
            "30,120.00,100.00,20.00,false,true"
    })
    void isUsable_legalInput_returnsExpectedResult(
            int expireOffsetDays,
            String amount,
            String threshold,
            String couponAmount,
            boolean used,
            boolean expected) {
        LocalDate today = LocalDate.now();
        Coupon coupon = new Coupon(
                "TEST",
                new BigDecimal(threshold),
                new BigDecimal(couponAmount),
                today.plusDays(expireOffsetDays),
                used);

        boolean actual = couponService.isUsable(coupon, new BigDecimal(amount));

        assertEquals(expected, actual,
                () -> "截止日=" + coupon.getExpireDate() + ", 今天=" + today
                        + ", 金额=" + amount + ", 门槛=" + threshold
                        + ", 已使用=" + used);
    }
}
