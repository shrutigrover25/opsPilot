package com.example.opspilot.alert;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.example.opspilot.analysis.AnalysisService;
import com.example.opspilot.incident.IncidentEvent;

/**
 * After an ingest commits: new and regressed errors are analysed first, so the alert already
 * carries the root cause. Spikes alert straight away.
 */
@Component
public class IncidentEventListener {

    private final AnalysisService analysisService;
    private final AlertService alertService;

    public IncidentEventListener(AnalysisService analysisService, AlertService alertService) {
        this.analysisService = analysisService;
        this.alertService = alertService;
    }

    @Async("incidentExecutor")
    @TransactionalEventListener
    public void on(IncidentEvent event) {
        if (event.type() != IncidentEvent.Type.SPIKE) {
            analysisService.analyze(event.incidentId());
        }
        alertService.alert(event.incidentId(), event.type());
    }
}
