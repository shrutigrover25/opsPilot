package com.example.opspilot.alert;

import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.example.opspilot.config.CopilotProperties;

/**
 * Posts to a Slack incoming webhook.
 */
@Component
public class SlackNotifier implements Notifier {

    private final CopilotProperties properties;
    private final RestClient http;

    public SlackNotifier(CopilotProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.http = builder.build();
    }

    @Override
    public String name() {
        return "slack";
    }

    @Override
    public boolean isConfigured() {
        return !properties.getAlerts().getSlackWebhookUrl().isBlank();
    }

    @Override
    public void send(Alert alert) {
        http.post()
                .uri(properties.getAlerts().getSlackWebhookUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload(alert))
                .retrieve()
                .toBodilessEntity();
    }

    static Map<String, Object> payload(Alert a) {
        StringBuilder body = new StringBuilder();
        body.append("*").append(escape(a.exceptionType())).append("*");
        if (a.message() != null && !a.message().isBlank()) {
            body.append(": ").append(escape(truncate(a.message(), 300)));
        }
        if (a.culprit() != null) {
            body.append("\nat `").append(escape(a.culprit())).append("`");
        }
        body.append("\nSeen ").append(a.occurrences()).append(" time(s)");
        if (a.summary() != null) {
            body.append("\n\n:mag: *Root cause* (").append(a.confidence()).append(" confidence)\n")
                    .append(escape(truncate(a.rootCause(), 1200)));
            if (a.suspect() != null) {
                body.append("\n:round_pushpin: `").append(escape(a.suspect())).append("`");
            }
            if (a.suggestedFix() != null) {
                body.append("\n:wrench: *Fix:* ").append(escape(truncate(a.suggestedFix(), 800)));
            }
        }
        return Map.of(
                "text", a.headline(),
                "blocks", List.of(
                        Map.of("type", "header", "text", Map.of("type", "plain_text", "text", truncate(a.headline(), 150))),
                        Map.of("type", "section", "text", Map.of("type", "mrkdwn", "text", body.toString())),
                        Map.of("type", "context", "elements", List.of(
                                Map.of("type", "mrkdwn", "text", "<" + a.link() + "|Open incident #" + a.incidentId() + ">")))));
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
