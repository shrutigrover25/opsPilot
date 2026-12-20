package com.example.opspilot.analysis;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * The structured answer the model must return. Spring AI turns this record into a JSON schema
 * that is added to the prompt, and maps the reply back onto it.
 */
public record RootCauseAnalysis(
        @JsonPropertyDescription("One sentence a developer can read in a Slack alert")
        String summary,
        @JsonPropertyDescription("Why the error happens, pointing at the exact code and data involved")
        String rootCause,
        Category category,
        @JsonPropertyDescription("Path of the file that should be changed, as shown in the provided code")
        String suspectFile,
        @JsonPropertyDescription("Class.method that should be changed")
        String suspectMethod,
        @JsonPropertyDescription("Line number of the faulty line, or null if unknown")
        Integer suspectLine,
        @JsonPropertyDescription("How to fix it, in plain words")
        String suggestedFix,
        @JsonPropertyDescription("The fix as a unified diff against the shown code, or null")
        String patch,
        @JsonPropertyDescription("HIGH only if the provided code clearly shows the bug")
        Confidence confidence) {

    public enum Category {
        NULL_HANDLING, INPUT_VALIDATION, ARITHMETIC, BOUNDS, CONCURRENCY, DATABASE, CONFIGURATION,
        EXTERNAL_SERVICE, RESOURCE_EXHAUSTION, LOGIC, OTHER
    }

    public enum Confidence {
        LOW, MEDIUM, HIGH
    }
}
