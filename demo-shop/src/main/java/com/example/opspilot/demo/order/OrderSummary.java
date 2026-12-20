package com.example.opspilot.demo.order;

import java.math.BigDecimal;

public record OrderSummary(long orderId, String customerName, BigDecimal total, String deliveryCity, String estimatedDelivery) {
}
