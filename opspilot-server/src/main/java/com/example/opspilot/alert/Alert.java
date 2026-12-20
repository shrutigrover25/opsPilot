package com.example.opspilot.alert;

import com.example.opspilot.incident.IncidentEvent;

/**
 * A channel-independent alert. Notifiers format it for Slack, Telegram, etc.
 */
public record Alert(
        IncidentEvent.Type reason,
        Long incidentId,
        String service,
        String exceptionType,
        String message,
        String culprit,
        long occurrences,
        String summary,
        String rootCause,
        String suggestedFix,
        String suspect,
        String confidence,
        String link) {

    public String headline() {
        String what = switch (reason) {
            case NEW -> "New error";
            case REGRESSION -> "Regression: resolved error is back";
            case SPIKE -> "Error spike";
        };
        return what + " in " + service + ": " + simpleType();
    }

    public String simpleType() {
        return exceptionType.substring(exceptionType.lastIndexOf('.') + 1);
    }
}
