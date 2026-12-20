package com.example.opspilot.demo.order;

import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class DeliveryEstimator {

    private static final Map<String, Integer> DAYS_BY_CITY = Map.of("mumbai", 1, "pune", 2, "thane", 1);

    public String estimate(Address address) {
        String city = address.city().toLowerCase();
        int days = DAYS_BY_CITY.getOrDefault(city, 5);
        return days == 1 ? "Tomorrow" : "In " + days + " days";
    }
}
