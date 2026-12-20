package com.example.opspilot.demo.catalog;

import java.math.BigDecimal;

public record Product(long id, String name, BigDecimal price) {
}
