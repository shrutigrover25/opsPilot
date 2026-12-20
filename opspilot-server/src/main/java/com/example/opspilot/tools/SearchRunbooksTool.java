package com.example.opspilot.tools;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.opspilot.knowledge.RunbookService;

@Component
public class SearchRunbooksTool implements OpsPilotTool {

    private final RunbookService runbooks;

    public SearchRunbooksTool(RunbookService runbooks) {
        this.runbooks = runbooks;
    }

    @Override
    public String name() {
        return "search_runbooks";
    }

    @Override
    public String description() {
        return "Search uploaded runbooks and troubleshooting documents.";
    }

    @Override
    public Object execute(Map<String, Object> arguments) {
        int limit = ((Number) arguments.getOrDefault("limit", 4)).intValue();
        return runbooks.search(String.valueOf(arguments.getOrDefault("query", "")), limit);
    }
}
