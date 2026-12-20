package com.example.opspilot.analysis;

import java.util.List;

import com.example.opspilot.code.SourceLookup;
import com.example.opspilot.knowledge.RunbookSearchResult;

/**
 * Everything the model is shown about one incident.
 */
public record AnalysisContext(
        String service,
        String exceptionType,
        String message,
        String stackTrace,
        List<SourceLookup.Snippet> failingCode,
        List<RelatedCode> relatedCode,
        String recentLogs,
        long occurrences,
        List<RunbookSearchResult> runbooks) {

    public AnalysisContext(String service, String exceptionType, String message, String stackTrace,
                           List<SourceLookup.Snippet> failingCode, List<RelatedCode> relatedCode,
                           String recentLogs, long occurrences) {
        this(service, exceptionType, message, stackTrace, failingCode, relatedCode, recentLogs, occurrences, List.of());
    }

    public record RelatedCode(String path, String member, int startLine, int endLine, String code) {
    }
}
