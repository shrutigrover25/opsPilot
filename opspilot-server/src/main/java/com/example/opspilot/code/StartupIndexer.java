package com.example.opspilot.code;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.example.opspilot.config.CopilotProperties;

/**
 * Indexes every configured service once the app is up, in the background.
 */
@Component
public class StartupIndexer {

    private static final Logger log = LoggerFactory.getLogger(StartupIndexer.class);

    private final CodeIndexService indexService;
    private final CopilotProperties properties;

    public StartupIndexer(CodeIndexService indexService, CopilotProperties properties) {
        this.indexService = indexService;
        this.properties = properties;
    }

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void indexConfiguredServices() {
        for (CopilotProperties.ServiceConfig service : properties.getServices()) {
            if (!service.isIndexOnStartup()) {
                continue;
            }
            try {
                if (service.getGitUrl() != null && !service.getGitUrl().isBlank()) {
                    indexService.indexGit(service.getName(), service.getGitUrl(), service.getGitBranch());
                } else if (service.getSourcePath() != null && !service.getSourcePath().isBlank()) {
                    indexService.indexFolder(service.getName(), Path.of(service.getSourcePath()));
                }
            } catch (RuntimeException e) {
                log.warn("Startup indexing of {} failed: {}", service.getName(), e.getMessage());
            }
        }
    }
}
