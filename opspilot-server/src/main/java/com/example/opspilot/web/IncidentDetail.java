package com.example.opspilot.web;

import java.time.Instant;
import java.util.List;

import com.example.opspilot.analysis.Analysis;
import com.example.opspilot.incident.Occurrence;

public record IncidentDetail(IncidentSummary incident, List<OccurrenceView> occurrences, List<AnalysisView> analyses) {

    public record OccurrenceView(Long id, Instant occurredAt, String logger, String thread, String traceId,
                                 String message, String stackTrace, String recentLogs) {

        static OccurrenceView from(Occurrence o) {
            return new OccurrenceView(o.getId(), o.getOccurredAt(), o.getLogger(), o.getThread(), o.getTraceId(),
                    o.getMessage(), o.getStackTrace(), o.getRecentLogs());
        }
    }

    public record AnalysisView(Long id, String summary, String rootCause, String category, String suspectFile,
                               String suspectMethod, Integer suspectLine, String suggestedFix, String patch,
                               String confidence, String model, String evidence, Long durationMs, Instant createdAt) {

        static AnalysisView from(Analysis a) {
            return new AnalysisView(a.getId(), a.getSummary(), a.getRootCause(), a.getCategory(), a.getSuspectFile(),
                    a.getSuspectMethod(), a.getSuspectLine(), a.getSuggestedFix(), a.getPatch(), a.getConfidence(),
                    a.getModel(), a.getEvidence(), a.getDurationMs(), a.getCreatedAt());
        }
    }
}
