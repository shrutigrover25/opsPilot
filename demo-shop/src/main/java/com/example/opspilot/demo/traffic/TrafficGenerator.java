package com.example.opspilot.demo.traffic;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Sends a mix of good and bad requests to this app, like real users would.
 * Turned on with demo.traffic.enabled=true (the Docker Compose demo does this).
 */
@Component
@ConditionalOnProperty(name = "demo.traffic.enabled", havingValue = "true")
public class TrafficGenerator {

    private static final List<String> PATHS = List.of(
            "/orders/101/summary", "/orders/102/summary", "/orders/103/summary", "/orders/999/summary",
            "/pricing/emi?amount=1200&months=6", "/pricing/emi?amount=1000&months=3",
            "/pricing/emi?amount=2400&months=12&coupon=SAVE10", "/pricing/emi?amount=2400&months=12&coupon=SAVE10%",
            "/products?page=1", "/products?page=2", "/products?page=3");

    private final RestClient http;

    public TrafficGenerator(RestClient.Builder builder, @Value("${server.port:8081}") int port) {
        this.http = builder.baseUrl("http://localhost:" + port).build();
    }

    @Scheduled(initialDelayString = "${demo.traffic.initial-delay-ms:15000}", fixedDelayString = "${demo.traffic.every-ms:2000}")
    public void sendOne() {
        String path = PATHS.get(ThreadLocalRandom.current().nextInt(PATHS.size()));
        try {
            http.get().uri(path).retrieve().toBodilessEntity();
        } catch (RestClientResponseException ignored) {
            // errors are the point of this demo
        }
    }
}
