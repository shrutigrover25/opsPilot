package com.example.opspilot.demo.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PricingService {

    private static final Logger log = LoggerFactory.getLogger(PricingService.class);

    /** Splits an amount into equal monthly EMIs after applying the coupon. */
    public EmiQuote emi(BigDecimal amount, int months, String coupon) {
        log.info("EMI quote requested: amount={} months={} coupon={}", amount, months, coupon);
        BigDecimal discount = discount(amount, coupon);
        BigDecimal payable = amount.subtract(discount);
        BigDecimal monthly = payable.divide(BigDecimal.valueOf(months));
        return new EmiQuote(amount, months, monthly, discount);
    }

    BigDecimal discount(BigDecimal amount, String coupon) {
        if (coupon == null || coupon.isBlank()) {
            return BigDecimal.ZERO;
        }
        // coupons look like SAVE10 = 10% off
        int percent = Integer.parseInt(coupon.substring(4));
        return amount.multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
