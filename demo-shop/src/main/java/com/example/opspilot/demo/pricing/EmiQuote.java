package com.example.opspilot.demo.pricing;

import java.math.BigDecimal;

public record EmiQuote(BigDecimal amount, int months, BigDecimal monthlyInstallment, BigDecimal discount) {
}
