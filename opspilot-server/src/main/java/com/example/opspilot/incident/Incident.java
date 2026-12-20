package com.example.opspilot.incident;

import java.time.Instant;

import org.hibernate.annotations.DynamicUpdate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/**
 * Analysis status and alert time are changed with targeted update queries, so only dirty
 * columns are written when an occurrence is recorded.
 */
@Entity
@DynamicUpdate
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String fingerprint;

    @Column(nullable = false)
    private String service;

    @Column(nullable = false)
    private String exceptionType;

    private String messagePattern;

    /** The in-app method where the error was thrown, e.g. OrderService.applyCoupon:57. */
    private String culprit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IncidentStatus status = IncidentStatus.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisStatus analysisStatus = AnalysisStatus.PENDING;

    private long occurrenceCount;

    @Column(nullable = false)
    private Instant firstSeen;

    @Column(nullable = false)
    private Instant lastSeen;

    private Instant lastAlertedAt;

    private Instant resolvedAt;

    protected Incident() {
    }

    public Incident(String fingerprint, String service, String exceptionType, String messagePattern,
                    String culprit, Instant seenAt) {
        this.fingerprint = fingerprint;
        this.service = service;
        this.exceptionType = exceptionType;
        this.messagePattern = messagePattern;
        this.culprit = culprit;
        this.firstSeen = seenAt;
        this.lastSeen = seenAt;
    }

    /** Records one more occurrence. Returns true when a resolved incident came back (a regression). */
    public boolean recordOccurrence(Instant at) {
        occurrenceCount++;
        if (at.isAfter(lastSeen)) {
            lastSeen = at;
        }
        if (status == IncidentStatus.RESOLVED && resolvedAt != null && at.isAfter(resolvedAt)) {
            status = IncidentStatus.OPEN;
            resolvedAt = null;
            return true;
        }
        return false;
    }

    public void acknowledge() {
        if (status == IncidentStatus.OPEN) {
            status = IncidentStatus.ACKNOWLEDGED;
        }
    }

    public void resolve(Instant at) {
        status = IncidentStatus.RESOLVED;
        resolvedAt = at;
    }

    public void reopen() {
        status = IncidentStatus.OPEN;
        resolvedAt = null;
    }

    public Long getId() {
        return id;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public String getService() {
        return service;
    }

    public String getExceptionType() {
        return exceptionType;
    }

    public String getMessagePattern() {
        return messagePattern;
    }

    public String getCulprit() {
        return culprit;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public AnalysisStatus getAnalysisStatus() {
        return analysisStatus;
    }

    public long getOccurrenceCount() {
        return occurrenceCount;
    }

    public Instant getFirstSeen() {
        return firstSeen;
    }

    public Instant getLastSeen() {
        return lastSeen;
    }

    public Instant getLastAlertedAt() {
        return lastAlertedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }
}
