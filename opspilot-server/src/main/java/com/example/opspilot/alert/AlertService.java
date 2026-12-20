package com.example.opspilot.alert;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.opspilot.analysis.Analysis;
import com.example.opspilot.analysis.AnalysisRepository;
import com.example.opspilot.config.CopilotProperties;
import com.example.opspilot.incident.Incident;
import com.example.opspilot.incident.IncidentEvent;
import com.example.opspilot.incident.IncidentRepository;
import com.example.opspilot.incident.IncidentStatus;

/**
 * Decides whether an incident event is worth an alert and fans it out to every configured channel.
 */
@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final List<Notifier> notifiers;
    private final IncidentRepository incidents;
    private final AnalysisRepository analyses;
    private final CopilotProperties properties;
    private final TransactionTemplate tx;
    private final Clock clock;

    public AlertService(List<Notifier> notifiers, IncidentRepository incidents, AnalysisRepository analyses,
                        CopilotProperties properties, TransactionTemplate tx, Clock clock) {
        this.notifiers = notifiers;
        this.incidents = incidents;
        this.analyses = analyses;
        this.properties = properties;
        this.tx = tx;
        this.clock = clock;
    }

    /** Returns true when an alert was sent. */
    public boolean alert(Long incidentId, IncidentEvent.Type reason) {
        Instant now = clock.instant();
        // Claiming the alert under a row lock means two instances never alert twice for one spike.
        Optional<Alert> claimed = tx.execute(status -> incidents.lockById(incidentId)
                .filter(incident -> shouldAlert(incident, reason, now))
                .map(incident -> {
                    incidents.markAlerted(incidentId, now);
                    return toAlert(incident, reason, analyses.findFirstByIncidentIdOrderByCreatedAtDesc(incidentId));
                }));
        if (claimed == null || claimed.isEmpty()) {
            return false;
        }
        for (Notifier notifier : notifiers) {
            if (!notifier.isConfigured()) {
                continue;
            }
            try {
                notifier.send(claimed.get());
            } catch (RuntimeException e) {
                log.warn("Sending alert for incident {} via {} failed: {}", incidentId, notifier.name(), e.getMessage());
            }
        }
        return true;
    }

    private boolean shouldAlert(Incident incident, IncidentEvent.Type reason, Instant now) {
        if (reason == IncidentEvent.Type.NEW || reason == IncidentEvent.Type.REGRESSION) {
            return true;
        }
        // Spikes: stay quiet for acknowledged incidents and inside the cooldown window.
        if (incident.getStatus() != IncidentStatus.OPEN) {
            return false;
        }
        Instant last = incident.getLastAlertedAt();
        return last == null || last.plus(properties.getAlerts().getCooldown()).isBefore(now);
    }

    private Alert toAlert(Incident i, IncidentEvent.Type reason, Optional<Analysis> analysis) {
        String link = properties.getAlerts().getDashboardUrl().replaceAll("/+$", "") + "/#/incidents/" + i.getId();
        return new Alert(reason, i.getId(), i.getService(), i.getExceptionType(), i.getMessagePattern(), i.getCulprit(),
                i.getOccurrenceCount(),
                analysis.map(Analysis::getSummary).orElse(null),
                analysis.map(Analysis::getRootCause).orElse(null),
                analysis.map(Analysis::getSuggestedFix).orElse(null),
                analysis.map(a -> a.getSuspectFile() == null ? a.getSuspectMethod()
                        : a.getSuspectFile() + (a.getSuspectLine() == null ? "" : ":" + a.getSuspectLine())).orElse(null),
                analysis.map(Analysis::getConfidence).orElse(null),
                link);
    }
}
