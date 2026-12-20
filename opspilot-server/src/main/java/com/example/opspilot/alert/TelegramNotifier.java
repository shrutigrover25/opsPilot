package com.example.opspilot.alert;

import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.example.opspilot.config.CopilotProperties;

/**
 * Sends the alert through a Telegram bot (create one with @BotFather).
 */
@Component
public class TelegramNotifier implements Notifier {

    private final CopilotProperties properties;
    private final RestClient http;

    public TelegramNotifier(CopilotProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.http = builder.build();
    }

    @Override
    public String name() {
        return "telegram";
    }

    @Override
    public boolean isConfigured() {
        CopilotProperties.Alerts alerts = properties.getAlerts();
        return !alerts.getTelegramBotToken().isBlank() && !alerts.getTelegramChatId().isBlank();
    }

    @Override
    public void send(Alert alert) {
        CopilotProperties.Alerts alerts = properties.getAlerts();
        http.post()
                .uri(alerts.getTelegramApiUrl() + "/bot{token}/sendMessage", alerts.getTelegramBotToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "chat_id", alerts.getTelegramChatId(),
                        "parse_mode", "HTML",
                        "disable_web_page_preview", true,
                        "text", text(alert)))
                .retrieve()
                .toBodilessEntity();
    }

    static String text(Alert a) {
        StringBuilder t = new StringBuilder();
        t.append("🚨 <b>").append(html(a.headline())).append("</b>\n");
        t.append("<code>").append(html(a.exceptionType())).append("</code>");
        if (a.message() != null && !a.message().isBlank()) {
            t.append(": ").append(html(SlackNotifier.truncate(a.message(), 300)));
        }
        if (a.culprit() != null) {
            t.append("\nat <code>").append(html(a.culprit())).append("</code>");
        }
        t.append("\nSeen ").append(a.occurrences()).append(" time(s)");
        if (a.summary() != null) {
            t.append("\n\n🔍 <b>Root cause</b> (").append(html(a.confidence())).append(")\n")
                    .append(html(SlackNotifier.truncate(a.rootCause(), 1200)));
            if (a.suggestedFix() != null) {
                t.append("\n\n🔧 <b>Fix:</b> ").append(html(SlackNotifier.truncate(a.suggestedFix(), 800)));
            }
        }
        t.append("\n\n<a href=\"").append(html(a.link())).append("\">Open incident #").append(a.incidentId()).append("</a>");
        return t.toString();
    }

    private static String html(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
