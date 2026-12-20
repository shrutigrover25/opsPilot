package com.example.opspilot.ingest;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/logs")
public class LogIngestController {

    private final IngestService ingestService;

    public LogIngestController(IngestService ingestService) {
        this.ingestService = ingestService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Send a batch of log events (requires X-Api-Key)")
    public IngestResult ingest(@RequestBody @NotEmpty @Size(max = 1000) List<@Valid LogEventRequest> events) {
        return ingestService.ingest(events);
    }
}
