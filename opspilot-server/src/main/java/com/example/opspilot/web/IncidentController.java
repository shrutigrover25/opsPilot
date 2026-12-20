package com.example.opspilot.web;

import java.time.Clock;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.opspilot.analysis.AnalysisRepository;
import com.example.opspilot.analysis.AnalysisService;
import com.example.opspilot.incident.Incident;
import com.example.opspilot.incident.IncidentRepository;
import com.example.opspilot.incident.IncidentStatus;
import com.example.opspilot.incident.OccurrenceRepository;
import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {

    private final IncidentRepository incidents;
    private final OccurrenceRepository occurrences;
    private final AnalysisRepository analyses;
    private final AnalysisService analysisService;
    private final Clock clock;

    public IncidentController(IncidentRepository incidents, OccurrenceRepository occurrences, AnalysisRepository analyses,
                              AnalysisService analysisService, Clock clock) {
        this.incidents = incidents;
        this.occurrences = occurrences;
        this.analyses = analyses;
        this.analysisService = analysisService;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "List incidents, most recent first")
    public PageResponse<IncidentSummary> list(@RequestParam(required = false) String service,
                                              @RequestParam(required = false) IncidentStatus status,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        Page<Incident> result = incidents.search(service, status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
        return new PageResponse<>(result.getContent().stream().map(IncidentSummary::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @Operation(summary = "Incident with its latest occurrences and analyses")
    public IncidentDetail get(@PathVariable Long id) {
        Incident incident = find(id);
        return new IncidentDetail(IncidentSummary.from(incident),
                occurrences.findByIncidentIdOrderByOccurredAtDesc(id, PageRequest.of(0, 10)).stream()
                        .map(IncidentDetail.OccurrenceView::from).toList(),
                analyses.findByIncidentIdOrderByCreatedAtDesc(id).stream().map(IncidentDetail.AnalysisView::from).toList());
    }

    @PostMapping("/{id}/acknowledge")
    @Transactional
    public IncidentSummary acknowledge(@PathVariable Long id) {
        Incident incident = lock(id);
        incident.acknowledge();
        return IncidentSummary.from(incident);
    }

    @PostMapping("/{id}/resolve")
    @Transactional
    @Operation(summary = "Mark as fixed. If the error happens again it reopens as a regression.")
    public IncidentSummary resolve(@PathVariable Long id) {
        Incident incident = lock(id);
        incident.resolve(clock.instant());
        return IncidentSummary.from(incident);
    }

    @PostMapping("/{id}/reopen")
    @Transactional
    public IncidentSummary reopen(@PathVariable Long id) {
        Incident incident = lock(id);
        incident.reopen();
        return IncidentSummary.from(incident);
    }

    @PostMapping("/{id}/analyze")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Run the AI analysis again, e.g. after re-indexing the code")
    public List<IncidentDetail.AnalysisView> analyze(@PathVariable Long id) {
        find(id);
        if (!analysisService.isEnabled()) {
            throw new IllegalStateException("AI analysis is disabled: configure a chat model");
        }
        return analysisService.analyze(id).map(IncidentDetail.AnalysisView::from).map(List::of)
                .orElseThrow(() -> new IllegalStateException("analysis failed, see server logs"));
    }

    private Incident find(Long id) {
        return incidents.findById(id).orElseThrow(() -> new NotFoundException("incident " + id + " not found"));
    }

    private Incident lock(Long id) {
        return incidents.lockById(id).orElseThrow(() -> new NotFoundException("incident " + id + " not found"));
    }
}
