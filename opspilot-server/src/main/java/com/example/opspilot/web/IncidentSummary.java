package com.example.opspilot.web;

import java.time.Instant;

import com.example.opspilot.incident.AnalysisStatus;
import com.example.opspilot.incident.Incident;
import com.example.opspilot.incident.IncidentStatus;

public record IncidentSummary(Long id, String service, String exceptionType, String message, String culprit,
                              IncidentStatus status, AnalysisStatus analysisStatus, long occurrences,
                              Instant firstSeen, Instant lastSeen) {

    static IncidentSummary from(Incident i) {
        return new IncidentSummary(i.getId(), i.getService(), i.getExceptionType(), i.getMessagePattern(), i.getCulprit(),
                i.getStatus(), i.getAnalysisStatus(), i.getOccurrenceCount(), i.getFirstSeen(), i.getLastSeen());
    }
}
