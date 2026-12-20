package com.example.opspilot.incident;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class Occurrence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id")
    private Incident incident;

    @Column(nullable = false)
    private Instant occurredAt;

    private String logger;
    private String thread;
    private String traceId;
    private String message;

    @Column(nullable = false)
    private String stackTrace;

    /** Log lines the same service wrote just before the error. */
    private String recentLogs;

    protected Occurrence() {
    }

    public Occurrence(Incident incident, Instant occurredAt, String logger, String thread, String traceId,
                      String message, String stackTrace, String recentLogs) {
        this.incident = incident;
        this.occurredAt = occurredAt;
        this.logger = logger;
        this.thread = thread;
        this.traceId = traceId;
        this.message = message;
        this.stackTrace = stackTrace;
        this.recentLogs = recentLogs;
    }

    public Long getId() {
        return id;
    }

    public Incident getIncident() {
        return incident;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getLogger() {
        return logger;
    }

    public String getThread() {
        return thread;
    }

    public String getTraceId() {
        return traceId;
    }

    public String getMessage() {
        return message;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public String getRecentLogs() {
        return recentLogs;
    }
}
