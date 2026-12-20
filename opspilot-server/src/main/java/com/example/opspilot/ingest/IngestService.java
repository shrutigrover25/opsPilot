package com.example.opspilot.ingest;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.opspilot.config.CopilotProperties;
import com.example.opspilot.incident.Incident;
import com.example.opspilot.incident.IncidentEvent;
import com.example.opspilot.incident.IncidentRepository;
import com.example.opspilot.incident.Occurrence;
import com.example.opspilot.incident.OccurrenceRepository;

/**
 * Turns raw log events into incidents: parses each stack trace, fingerprints it, and either
 * opens a new incident or adds an occurrence to the existing one.
 */
@Service
public class IngestService {

    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    private final IncidentRepository incidents;
    private final OccurrenceRepository occurrences;
    private final RecentLogBuffer recentLogs;
    private final InAppFrameFilter inAppFilter;
    private final CopilotProperties properties;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;
    private final Clock clock;

    public IngestService(IncidentRepository incidents, OccurrenceRepository occurrences, RecentLogBuffer recentLogs,
                         InAppFrameFilter inAppFilter, CopilotProperties properties, ApplicationEventPublisher events,
                         TransactionTemplate tx, Clock clock) {
        this.incidents = incidents;
        this.occurrences = occurrences;
        this.recentLogs = recentLogs;
        this.inAppFilter = inAppFilter;
        this.properties = properties;
        this.events = events;
        this.tx = tx;
        this.clock = clock;
    }

    public IngestResult ingest(List<LogEventRequest> batch) {
        int errors = 0;
        int created = 0;
        int unparseable = 0;
        for (LogEventRequest event : batch) {
            if (event.isError()) {
                errors++;
                // Context is taken before the error line itself is added.
                String context = recentLogs.snapshot(event.service());
                try {
                    if (recordError(event, context)) {
                        created++;
                    }
                } catch (IllegalArgumentException e) {
                    unparseable++;
                    log.debug("Skipping unparseable stack trace from {}: {}", event.service(), e.getMessage());
                }
            }
            recentLogs.append(event);
        }
        return new IngestResult(batch.size(), errors, created, unparseable);
    }

    /** Returns true when the event opened a new incident. */
    boolean recordError(LogEventRequest event, String context) {
        ParsedStackTrace trace = StackTraceParser.parse(event.stackTrace());
        ParsedStackTrace.ExceptionInfo root = trace.rootCause();
        Predicate<StackFrame> inApp = inAppFilter.forService(event.service());
        List<StackFrame> appFrames = trace.inAppFrames(inApp);
        String fingerprint = Fingerprinter.fingerprint(event.service(), root, appFrames,
                properties.getGrouping().getFingerprintFrames());
        String culprit = appFrames.isEmpty() ? null : appFrames.get(0).shortForm();
        Instant at = event.timestamp() != null ? event.timestamp() : clock.instant();

        Boolean isNew = tx.execute(status -> {
            boolean inserted = incidents.insertIfAbsent(fingerprint, event.service(), root.type(),
                    Fingerprinter.normalizeMessage(root.message()), culprit, at) == 1;
            Incident incident = incidents.lockByFingerprint(fingerprint).orElseThrow();
            boolean regression = incident.recordOccurrence(at);
            occurrences.save(new Occurrence(incident, at, event.logger(), event.thread(), event.traceId(),
                    event.message(), event.stackTrace(), context));

            if (inserted) {
                events.publishEvent(new IncidentEvent(incident.getId(), IncidentEvent.Type.NEW));
            } else if (regression) {
                events.publishEvent(new IncidentEvent(incident.getId(), IncidentEvent.Type.REGRESSION));
            } else {
                Instant windowStart = clock.instant().minus(properties.getAlerts().getSpikeWindow());
                long recent = occurrences.countByIncidentIdAndOccurredAtAfter(incident.getId(), windowStart);
                if (recent >= properties.getAlerts().getSpikeThreshold()) {
                    events.publishEvent(new IncidentEvent(incident.getId(), IncidentEvent.Type.SPIKE));
                }
            }
            return inserted;
        });
        return Boolean.TRUE.equals(isNew);
    }
}
