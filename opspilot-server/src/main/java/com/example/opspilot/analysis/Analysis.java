package com.example.opspilot.analysis;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Analysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long incidentId;

    @Column(nullable = false)
    private String summary;

    @Column(nullable = false)
    private String rootCause;

    private String category;
    private String suspectFile;
    private String suspectMethod;
    private Integer suspectLine;
    private String suggestedFix;
    private String patch;
    private String confidence;
    private String model;

    /** The source snippets and related code the model was shown, so a human can check its reasoning. */
    private String evidence;

    private Long durationMs;

    @Column(nullable = false)
    private Instant createdAt;

    protected Analysis() {
    }

    public Analysis(Long incidentId, RootCauseAnalysis result, String model, String evidence,
                    long durationMs, Instant createdAt) {
        this.incidentId = incidentId;
        this.summary = result.summary();
        this.rootCause = result.rootCause();
        this.category = result.category() == null ? null : result.category().name();
        this.suspectFile = result.suspectFile();
        this.suspectMethod = result.suspectMethod();
        this.suspectLine = result.suspectLine();
        this.suggestedFix = result.suggestedFix();
        this.patch = result.patch();
        this.confidence = result.confidence() == null ? null : result.confidence().name();
        this.model = model;
        this.evidence = evidence;
        this.durationMs = durationMs;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public String getSummary() {
        return summary;
    }

    public String getRootCause() {
        return rootCause;
    }

    public String getCategory() {
        return category;
    }

    public String getSuspectFile() {
        return suspectFile;
    }

    public String getSuspectMethod() {
        return suspectMethod;
    }

    public Integer getSuspectLine() {
        return suspectLine;
    }

    public String getSuggestedFix() {
        return suggestedFix;
    }

    public String getPatch() {
        return patch;
    }

    public String getConfidence() {
        return confidence;
    }

    public String getModel() {
        return model;
    }

    public String getEvidence() {
        return evidence;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
