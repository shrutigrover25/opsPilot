package com.example.opspilot.analysis;

import java.time.Clock;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.opspilot.config.AiComponents;
import com.example.opspilot.config.CopilotProperties;
import com.example.opspilot.incident.AnalysisStatus;
import com.example.opspilot.incident.Incident;
import com.example.opspilot.incident.IncidentRepository;
import com.example.opspilot.incident.Occurrence;
import com.example.opspilot.incident.OccurrenceRepository;

/**
 * Asks the LLM for a root cause, using the evidence gathered by {@link AnalysisContextBuilder}.
 */
@Service
public class AnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);

    private final ChatClient chatClient;
    private final AnalysisContextBuilder contextBuilder;
    private final IncidentRepository incidents;
    private final OccurrenceRepository occurrences;
    private final AnalysisRepository analyses;
    private final CopilotProperties properties;
    private final TransactionTemplate tx;
    private final Clock clock;

    public AnalysisService(AiComponents ai, AnalysisContextBuilder contextBuilder, IncidentRepository incidents,
                           OccurrenceRepository occurrences, AnalysisRepository analyses, CopilotProperties properties,
                           TransactionTemplate tx, Clock clock) {
        this.chatClient = ai.chatClient().map(c -> c.mutate().defaultSystem(PromptFactory.SYSTEM).build()).orElse(null);
        this.contextBuilder = contextBuilder;
        this.incidents = incidents;
        this.occurrences = occurrences;
        this.analyses = analyses;
        this.properties = properties;
        this.tx = tx;
        this.clock = clock;
    }

    public boolean isEnabled() {
        return chatClient != null && properties.getAnalysis().isEnabled();
    }

    /**
     * Runs a fresh analysis of the incident's latest occurrence. Never throws: failures are
     * recorded on the incident so the alert still goes out.
     */
    public Optional<Analysis> analyze(Long incidentId) {
        if (!isEnabled()) {
            setStatus(incidentId, AnalysisStatus.DISABLED);
            return Optional.empty();
        }
        setStatus(incidentId, AnalysisStatus.RUNNING);
        long started = System.currentTimeMillis();
        try {
            Incident incident = incidents.findById(incidentId).orElseThrow();
            Occurrence occurrence = occurrences.findFirstByIncidentIdOrderByOccurredAtDesc(incidentId).orElseThrow();
            AnalysisContext context = contextBuilder.build(incident, occurrence);

            ResponseEntity<ChatResponse, RootCauseAnalysis> response = chatClient.prompt()
                    .user(PromptFactory.user(context))
                    .call()
                    .responseEntity(RootCauseAnalysis.class);
            RootCauseAnalysis result = response.entity();
            if (result == null || result.rootCause() == null || result.summary() == null) {
                throw new IllegalStateException("model returned an incomplete answer");
            }
            String model = response.response() == null || response.response().getMetadata() == null
                    ? null : response.response().getMetadata().getModel();

            Analysis saved = tx.execute(status -> {
                Analysis analysis = analyses.save(new Analysis(incidentId, result, model, PromptFactory.evidence(context),
                        System.currentTimeMillis() - started, clock.instant()));
                incidents.updateAnalysisStatus(incidentId, AnalysisStatus.DONE);
                return analysis;
            });
            log.info("Analysed incident {} in {} ms: {}", incidentId, System.currentTimeMillis() - started, result.summary());
            return Optional.ofNullable(saved);
        } catch (RuntimeException e) {
            log.warn("Analysis of incident {} failed: {}", incidentId, e.getMessage());
            setStatus(incidentId, AnalysisStatus.FAILED);
            return Optional.empty();
        }
    }

    private void setStatus(Long incidentId, AnalysisStatus status) {
        tx.executeWithoutResult(s -> incidents.updateAnalysisStatus(incidentId, status));
    }
}
