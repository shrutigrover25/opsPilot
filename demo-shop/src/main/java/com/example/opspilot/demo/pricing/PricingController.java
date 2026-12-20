package com.example.opspilot.demo.pricing;

import java.math.BigDecimal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/pricing")
public class PricingController {

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @GetMapping("/emi")
    public EmiQuote emi(@RequestParam BigDecimal amount, @RequestParam(defaultValue = "6") int months,
                        @RequestParam(required = false) String coupon) {
        return pricingService.emi(amount, months, coupon);
    }
}
