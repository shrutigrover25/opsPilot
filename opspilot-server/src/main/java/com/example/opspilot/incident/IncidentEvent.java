package com.example.opspilot.incident;

/**
 * Published inside the ingest transaction and handled after it commits.
 */
public record IncidentEvent(Long incidentId, Type type) {

    public enum Type {
        /** First time this error was seen. */
        NEW,
        /** A resolved incident happened again. */
        REGRESSION,
        /** The error rate crossed the spike threshold. */
        SPIKE
    }
}
