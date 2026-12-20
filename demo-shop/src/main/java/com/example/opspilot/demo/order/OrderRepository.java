package com.example.opspilot.demo.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Repository;

/**
 * In-memory data so the demo runs without a database.
 */
@Repository
public class OrderRepository {

    private final Map<Long, Customer> customers = Map.of(
            1L, new Customer(1, "Asha Patil", "asha@example.com", new Address("12 MG Road", "Pune", "411001")),
            2L, new Customer(2, "Rohan Mehta", "rohan@example.com", new Address("4 Linking Road", "Mumbai", "400050")),
            // signed up with a phone number only, never added an address
            3L, new Customer(3, "Imran Shaikh", "imran@example.com", null));

    private final Map<Long, Order> orders = Map.of(
            101L, new Order(101, 1, new BigDecimal("1499.00"), LocalDate.now().minusDays(1)),
            102L, new Order(102, 2, new BigDecimal("899.50"), LocalDate.now()),
            103L, new Order(103, 3, new BigDecimal("2599.00"), LocalDate.now()));

    public Optional<Order> findOrder(long id) {
        return Optional.ofNullable(orders.get(id));
    }

    public Optional<Customer> findCustomer(long id) {
        return Optional.ofNullable(customers.get(id));
    }
}
