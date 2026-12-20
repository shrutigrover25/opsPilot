package com.example.opspilot.analysis;

import com.example.opspilot.code.SourceLookup;

/**
 * Builds the prompt. Kept free of Spring so it can be unit tested and tuned easily.
 */
final class PromptFactory {

    static final String SYSTEM = """
            You are a senior Java engineer on call for a production Spring Boot service.
            You get an exception, the source code at the failing lines, related code found by search,
            and the log lines written just before the error. Find the root cause and propose a fix.

            Rules:
            - Base every claim on the code and logs you are shown. Never invent classes, methods or files.
            - In the failing code, the line marked with "→" is where that stack frame was executing.
            - The first snippet is closest to where the exception was thrown; later snippets are its callers.
            - Prefer fixing the cause (bad input handling, missing null check, wrong formula) over catching the exception.
            - If the shown code is not enough to be sure, say what is missing and set confidence to LOW.
            - The patch must be a unified diff that only touches the shown code, or null.
            """;

    private PromptFactory() {
    }

    static String user(AnalysisContext ctx) {
        StringBuilder p = new StringBuilder();
        p.append("Service: ").append(ctx.service()).append('\n');
        p.append("Error: ").append(ctx.exceptionType());
        if (ctx.message() != null) {
            p.append(": ").append(ctx.message());
        }
        p.append("\nSeen ").append(ctx.occurrences()).append(" time(s).\n\n");

        p.append("## Stack trace\n```\n").append(ctx.stackTrace()).append("\n```\n\n");

        p.append("## Failing code\n");
        if (ctx.failingCode().isEmpty()) {
            p.append("(source code for the failing frames is not indexed)\n\n");
        }
        for (SourceLookup.Snippet s : ctx.failingCode()) {
            p.append("### ").append(s.path()).append(" — ").append(s.className()).append('.').append(s.method())
                    .append(" line ").append(s.line()).append("\n```java\n").append(s.code()).append("\n```\n\n");
        }

        if (!ctx.relatedCode().isEmpty()) {
            p.append("## Related code\n");
            for (AnalysisContext.RelatedCode r : ctx.relatedCode()) {
                p.append("### ").append(r.path()).append(" lines ").append(r.startLine()).append('-').append(r.endLine())
                        .append("\n```java\n").append(r.code()).append("\n```\n\n");
            }
        }

        if (ctx.recentLogs() != null && !ctx.recentLogs().isBlank()) {
            p.append("## Logs just before the error\n```\n").append(ctx.recentLogs()).append("\n```\n");
        }
        if (!ctx.runbooks().isEmpty()) {
            p.append("\n## Relevant runbooks\n");
            for (var runbook : ctx.runbooks()) {
                p.append("### ").append(runbook.title()).append("\n")
                        .append(runbook.text()).append("\n\n");
            }
        }
        return p.toString();
    }

    /** What gets stored next to the analysis so a human can audit the answer. */
    static String evidence(AnalysisContext ctx) {
        StringBuilder e = new StringBuilder();
        for (SourceLookup.Snippet s : ctx.failingCode()) {
            e.append("// ").append(s.path()).append(" (").append(s.className()).append('.').append(s.method())
                    .append(")\n").append(s.code()).append("\n\n");
        }
        for (AnalysisContext.RelatedCode r : ctx.relatedCode()) {
            e.append("// related: ").append(r.path()).append(" lines ").append(r.startLine()).append('-')
                    .append(r.endLine()).append('\n');
        }
        return e.toString().stripTrailing();
    }
}
