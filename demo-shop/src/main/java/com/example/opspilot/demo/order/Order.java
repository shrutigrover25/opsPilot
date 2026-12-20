package com.example.opspilot.demo.order;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Order(long id, long customerId, BigDecimal total, LocalDate placedOn) {
}
