package com.example.opspilot.demo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;

/**
 * The demo bugs must stay reproducible, otherwise the opsPilot demo has nothing to show.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "copilot.url=")
class DemoShopTest {

    @Autowired
    TestRestTemplate http;

    @Test
    void happyPathsWork() {
        assertThat(http.getForEntity("/orders/101/summary", String.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.getForEntity("/pricing/emi?amount=1200&months=6", String.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.getForEntity("/products?page=1", String.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(http.getForEntity("/orders/999/summary", String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void plantedBugsFail() {
        assertThat(http.getForEntity("/orders/103/summary", String.class).getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(http.getForEntity("/pricing/emi?amount=1000&months=3", String.class).getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(http.getForEntity("/pricing/emi?amount=2400&months=12&coupon=SAVE10%", String.class).getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(http.getForEntity("/products?page=3", String.class).getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
