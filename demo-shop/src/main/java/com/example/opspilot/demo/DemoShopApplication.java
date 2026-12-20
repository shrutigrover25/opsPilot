package com.example.opspilot.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * A small shop API with a few realistic bugs left in on purpose, so opsPilot has
 * something to catch. Every bug is reachable through a normal-looking request.
 */
@SpringBootApplication
@EnableScheduling
public class DemoShopApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoShopApplication.class, args);
    }
}
