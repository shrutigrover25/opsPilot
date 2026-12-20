package com.example.opspilot.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.opspilot.incident.IncidentEvent;

class NotifierFormatTest {

    private final Alert alert = new Alert(IncidentEvent.Type.NEW, 7L, "demo-shop", "java.lang.NullPointerException",
            "Cannot invoke <Address.city()>", "DeliveryEstimator.estimate:13", 3,
            "Customers without an address crash the order summary",
            "estimate() calls address.city() but address is null for customer 3", "Return a default estimate",
            "src/DeliveryEstimator.java:13", "HIGH", "http://copilot/#/incidents/7");

    @Test
    void headlineDependsOnReason() {
        assertThat(alert.headline()).isEqualTo("New error in demo-shop: NullPointerException");
    }

    @Test
    @SuppressWarnings("unchecked")
    void slackEscapesUserContent() {
        Map<String, Object> payload = SlackNotifier.payload(alert);
        List<Map<String, Object>> blocks = (List<Map<String, Object>>) payload.get("blocks");
        String body = (String) ((Map<String, Object>) blocks.get(1).get("text")).get("text");

        assertThat(body).contains("&lt;Address.city()&gt;").contains("*Root cause* (HIGH confidence)")
                .contains("Return a default estimate");
    }

    @Test
    void telegramUsesHtmlAndLinksToTheIncident() {
        String text = TelegramNotifier.text(alert);

        assertThat(text).contains("<b>New error in demo-shop: NullPointerException</b>")
                .contains("&lt;Address.city()&gt;")
                .contains("<a href=\"http://copilot/#/incidents/7\">Open incident #7</a>");
    }
}
