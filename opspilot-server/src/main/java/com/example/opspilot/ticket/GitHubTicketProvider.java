package com.example.opspilot.ticket;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnExpression("environment['opspilot.github.token'] != null and environment['opspilot.github.token'].length() > 0 and environment['opspilot.github.repository'] != null and environment['opspilot.github.repository'].length() > 0")
public class GitHubTicketProvider implements TicketProvider {

    private final RestClient client;
    private final String repository;

    public GitHubTicketProvider(
            @Value("${opspilot.github.token}") String token,
            @Value("${opspilot.github.repository:}") String repository) {
        if (repository.isBlank() || !repository.contains("/")) {
            throw new IllegalStateException("opspilot.github.repository must be owner/repository");
        }
        this.repository = repository;
        this.client = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Authorization", "Bearer " + token)
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    @Override
    public String providerName() {
        return "github";
    }

    @Override
    public String create(String title, String description) {
        Map response = client.post()
                .uri("/repos/{repository}/issues", repository)
                .body(Map.of("title", title, "body", description == null ? "" : description))
                .retrieve()
                .body(Map.class);
        if (response == null || response.get("number") == null) {
            throw new IllegalStateException("GitHub did not return a created issue");
        }
        return String.valueOf(response.get("html_url"));
    }
}
