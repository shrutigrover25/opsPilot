package com.example.opspilot.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;

import com.example.opspilot.config.CopilotProperties;
import com.example.opspilot.incident.IncidentEvent;

class TelegramNotifierTest {

    @Test
    void postsToTheBotApi() throws IOException {
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] ok = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, ok.length);
            exchange.getResponseBody().write(ok);
            exchange.close();
        });
        server.start();
        try {
            CopilotProperties properties = new CopilotProperties();
            properties.getAlerts().setTelegramApiUrl("http://127.0.0.1:" + server.getAddress().getPort());
            properties.getAlerts().setTelegramBotToken("123:abc");
            properties.getAlerts().setTelegramChatId("-1001");
            TelegramNotifier notifier = new TelegramNotifier(properties, RestClient.builder());

            assertThat(notifier.isConfigured()).isTrue();
            notifier.send(new Alert(IncidentEvent.Type.SPIKE, 1L, "shop", "java.lang.IllegalStateException", null, null,
                    40, null, null, null, null, null, "http://x/#/incidents/1"));
        } finally {
            server.stop(0);
        }

        assertThat(path.get()).isEqualTo("/bot123:abc/sendMessage");
        assertThat(body.get()).contains("\"chat_id\":\"-1001\"").contains("Error spike in shop");
    }

    @Test
    void staysOffWithoutToken() {
        assertThat(new TelegramNotifier(new CopilotProperties(), RestClient.builder()).isConfigured()).isFalse();
    }
}
