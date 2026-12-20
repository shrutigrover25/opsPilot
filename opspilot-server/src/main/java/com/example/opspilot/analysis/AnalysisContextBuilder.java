package com.example.opspilot.analysis;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Component;

import com.example.opspilot.code.SourceLookup;
import com.example.opspilot.config.AiComponents;
import com.example.opspilot.config.CopilotProperties;
import com.example.opspilot.incident.Incident;
import com.example.opspilot.incident.Occurrence;
import com.example.opspilot.ingest.InAppFrameFilter;
import com.example.opspilot.ingest.ParsedStackTrace;
import com.example.opspilot.ingest.StackFrame;
import com.example.opspilot.ingest.StackTraceParser;
import com.example.opspilot.knowledge.RunbookSearchResult;
import com.example.opspilot.knowledge.RunbookService;

/**
 * Collects the evidence for one incident: the exact failing lines from the stack trace
 * (deterministic lookup) plus similar code found by vector search (RAG).
 */
@Component
public class AnalysisContextBuilder {

    private static final int MAX_FRAMES_PER_EXCEPTION = 25;

    private final SourceLookup sourceLookup;
    private final VectorStore vectorStore;
    private final InAppFrameFilter inAppFilter;
    private final CopilotProperties properties;
    private final RunbookService runbooks;

    public AnalysisContextBuilder(SourceLookup sourceLookup, AiComponents ai, InAppFrameFilter inAppFilter,
                                  CopilotProperties properties, RunbookService runbooks) {
        this.sourceLookup = sourceLookup;
        this.vectorStore = ai.vectorStore().orElse(null);
        this.inAppFilter = inAppFilter;
        this.properties = properties;
        this.runbooks = runbooks;
    }

    public AnalysisContext build(Incident incident, Occurrence occurrence) {
        CopilotProperties.Analysis config = properties.getAnalysis();
        ParsedStackTrace trace = StackTraceParser.parse(occurrence.getStackTrace());
        Predicate<StackFrame> inApp = inAppFilter.forService(incident.getService());
        List<StackFrame> appFrames = trace.inAppFrames(inApp);

        List<SourceLookup.Snippet> failingCode = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (StackFrame frame : appFrames) {
            if (failingCode.size() >= config.getFramesWithSource()) {
                break;
            }
            if (seen.add(frame.className() + "#" + frame.method())) {
                sourceLookup.snippet(incident.getService(), frame, config.getSnippetRadius()).ifPresent(failingCode::add);
            }
        }

        ParsedStackTrace.ExceptionInfo root = trace.rootCause();
        List<AnalysisContext.RelatedCode> related = related(incident.getService(), root, appFrames, failingCode);

        List<RunbookSearchResult> runbookMatches = runbooks.search(
                root.simpleType() + " " + (root.message() == null ? "" : root.message()), 4);
        return new AnalysisContext(incident.getService(), root.type(), root.message(), compact(trace, inApp),
                failingCode, related, occurrence.getRecentLogs(), incident.getOccurrenceCount(), runbookMatches);
    }

    private List<AnalysisContext.RelatedCode> related(String service, ParsedStackTrace.ExceptionInfo root,
                                                      List<StackFrame> appFrames, List<SourceLookup.Snippet> shown) {
        int topK = properties.getAnalysis().getRelatedChunks();
        if (topK <= 0 || vectorStore == null) {
            return List.of();
        }
        StringBuilder query = new StringBuilder(root.simpleType());
        if (root.message() != null) {
            query.append(": ").append(root.message());
        }
        appFrames.stream().limit(3).forEach(f -> query.append('\n').append(f.simpleClassName()).append('.').append(f.method()));

        List<Document> hits = vectorStore.similaritySearch(SearchRequest.builder()
                .query(query.toString())
                .topK(topK + shown.size())
                .similarityThreshold(properties.getAnalysis().getSimilarityThreshold())
                .filterExpression(new FilterExpressionBuilder().eq("service", service).build())
                .build());
        if (hits == null) {
            return List.of();
        }
        List<AnalysisContext.RelatedCode> result = new ArrayList<>();
        for (Document hit : hits) {
            Map<String, Object> meta = hit.getMetadata();
            String path = String.valueOf(meta.get("path"));
            int start = toInt(meta.get("startLine"));
            int end = toInt(meta.get("endLine"));
            // skip code the failing-line snippets already show
            boolean duplicate = shown.stream().anyMatch(s -> s.path().equals(path) && s.line() >= start && s.line() <= end);
            if (!duplicate && result.size() < topK) {
                result.add(new AnalysisContext.RelatedCode(path, String.valueOf(meta.get("member")), start, end, hit.getText()));
            }
        }
        return result;
    }

    /**
     * The stack trace with runs of framework frames folded away: every app frame is kept, plus the
     * first two frames of each library run (usually the JDK method that actually threw).
     */
    static String compact(ParsedStackTrace trace, Predicate<StackFrame> inApp) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < trace.chain().size(); i++) {
            ParsedStackTrace.ExceptionInfo e = trace.chain().get(i);
            out.append(i == 0 ? "" : "Caused by: ").append(e.type());
            if (e.message() != null) {
                out.append(": ").append(e.message());
            }
            out.append('\n');
            int libraryRun = 0;
            int shown = 0;
            for (StackFrame frame : e.frames()) {
                if (shown >= MAX_FRAMES_PER_EXCEPTION) {
                    break;
                }
                if (inApp.test(frame)) {
                    libraryRun = flush(out, libraryRun);
                    out.append("\tat ").append(frame).append('\n');
                    shown++;
                } else if (++libraryRun <= 2) {
                    out.append("\tat ").append(frame).append('\n');
                    shown++;
                }
            }
            flush(out, libraryRun);
        }
        return out.toString().stripTrailing();
    }

    private static int flush(StringBuilder out, int libraryRun) {
        if (libraryRun > 2) {
            out.append("\t... ").append(libraryRun - 2).append(" framework frames\n");
        }
        return 0;
    }

    private static int toInt(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
