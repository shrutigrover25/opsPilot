package com.example.opspilot.ingest;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * One log line sent by a service. Matches what the demo's Logback appender sends.
 */
public record LogEventRequest(
        @NotBlank @Size(max = 100) String service,
        Instant timestamp,
        @NotBlank @Size(max = 10) String level,
        @Size(max = 300) String logger,
        @Size(max = 200) String thread,
        @Size(max = 100) String traceId,
        @Size(max = 20_000) String message,
        @Size(max = 100_000) String stackTrace) {

    public boolean isError() {
        return stackTrace != null && !stackTrace.isBlank()
                && ("ERROR".equalsIgnoreCase(level) || "FATAL".equalsIgnoreCase(level) || "WARN".equalsIgnoreCase(level));
    }
}
