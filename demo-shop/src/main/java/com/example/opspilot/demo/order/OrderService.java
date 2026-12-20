package com.example.opspilot.demo.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository repository;
    private final DeliveryEstimator deliveryEstimator;

    public OrderService(OrderRepository repository, DeliveryEstimator deliveryEstimator) {
        this.repository = repository;
        this.deliveryEstimator = deliveryEstimator;
    }

    public OrderSummary summary(long orderId) {
        log.info("Building summary for order {}", orderId);
        Order order = repository.findOrder(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        Customer customer = repository.findCustomer(order.customerId()).orElseThrow();
        log.debug("Order {} belongs to customer {}", orderId, customer.id());

        String eta = deliveryEstimator.estimate(customer.address());
        String city = customer.address() == null ? null : customer.address().city();
        return new OrderSummary(order.id(), customer.name(), order.total(), city, eta);
    }
}
