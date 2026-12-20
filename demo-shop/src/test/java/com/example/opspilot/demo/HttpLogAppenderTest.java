package com.example.opspilot.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import com.sun.net.httpserver.HttpServer;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import com.example.opspilot.demo.logging.HttpLogAppender;

class HttpLogAppenderTest {

    private HttpServer server;
    private final List<String> bodies = new CopyOnWriteArrayList<>();
    private final List<String> keys = new CopyOnWriteArrayList<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/logs", exchange -> {
            keys.add(exchange.getRequestHeaders().getFirst("X-Api-Key"));
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(202, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void shipsBatchesWithStackTraces() throws Exception {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        HttpLogAppender appender = new HttpLogAppender();
        appender.setContext(context);
        appender.setUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1/logs");
        appender.setApiKey("secret");
        appender.setService("demo-shop");
        appender.setFlushIntervalMs(50);
        appender.start();

        Logger logger = context.getLogger("test.Shipper");
        logger.addAppender(appender);
        try {
            logger.info("placing order {}", 42);
            logger.error("order failed", new IllegalStateException("stock is negative"));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (String.join("", bodies).split("\"level\"").length < 3 && System.nanoTime() < deadline) {
                Thread.sleep(20);
            }
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        String all = String.join("", bodies);
        assertThat(all).contains("\"service\":\"demo-shop\"")
                .contains("placing order 42")
                .contains("java.lang.IllegalStateException: stock is negative")
                .contains("at com.example.opspilot.demo.HttpLogAppenderTest.shipsBatchesWithStackTraces");
        assertThat(keys).containsOnly("secret");
    }
}
