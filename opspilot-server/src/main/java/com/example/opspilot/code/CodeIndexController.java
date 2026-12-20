package com.example.opspilot.code;

import java.nio.file.Path;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.opspilot.config.CopilotProperties;
import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/api/v1/services")
public class CodeIndexController {

    private final CodeIndexService indexService;
    private final CopilotProperties properties;

    public CodeIndexController(CodeIndexService indexService, CopilotProperties properties) {
        this.indexService = indexService;
        this.properties = properties;
    }

    /** Optional overrides; when empty the service's configured source is used. */
    public record IndexRequest(String gitUrl, String branch) {
    }

    @PostMapping("/{service}/index")
    @Operation(summary = "Re-index a service's source code, e.g. from CI after a deploy (requires X-Api-Key)")
    public CodeIndexService.IndexResult index(@PathVariable String service,
                                              @RequestBody(required = false) IndexRequest request) {
        if (request != null && request.gitUrl() != null && !request.gitUrl().isBlank()) {
            return indexService.indexGit(service, request.gitUrl(), request.branch() == null ? "main" : request.branch());
        }
        CopilotProperties.ServiceConfig config = properties.service(service)
                .orElseThrow(() -> new IllegalArgumentException("unknown service " + service + "; pass a gitUrl"));
        if (config.getGitUrl() != null && !config.getGitUrl().isBlank()) {
            return indexService.indexGit(service, config.getGitUrl(), config.getGitBranch());
        }
        if (config.getSourcePath() == null || config.getSourcePath().isBlank()) {
            throw new IllegalArgumentException("service " + service + " has no source-path or git-url configured");
        }
        return indexService.indexFolder(service, Path.of(config.getSourcePath()));
    }
}
