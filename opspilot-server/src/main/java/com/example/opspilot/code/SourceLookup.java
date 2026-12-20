package com.example.opspilot.code;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.opspilot.ingest.StackFrame;

/**
 * Finds the exact lines a stack frame points to.
 */
@Component
public class SourceLookup {

    private final SourceFileRepository sourceFiles;

    public SourceLookup(SourceFileRepository sourceFiles) {
        this.sourceFiles = sourceFiles;
    }

    public record Snippet(String path, String className, String method, int line, String code) {
    }

    public Optional<Snippet> snippet(String service, StackFrame frame, int radius) {
        if (frame.line() <= 0) {
            return Optional.empty();
        }
        return sourceFiles.findByServiceAndClassName(service, frame.topLevelClass())
                .map(file -> new Snippet(file.getPath(), frame.className(), frame.method(), frame.line(),
                        numbered(file.getContent(), frame.line(), radius)));
    }

    /** Lines around {@code target}, numbered, with the failing line marked by "→". */
    static String numbered(String content, int target, int radius) {
        String[] lines = content.split("\\R", -1);
        int from = Math.max(1, target - radius);
        int to = Math.min(lines.length, target + radius);
        int width = String.valueOf(to).length();
        StringBuilder out = new StringBuilder();
        for (int i = from; i <= to; i++) {
            out.append(i == target ? "→ " : "  ")
                    .append(String.format("%" + width + "d", i))
                    .append(" | ")
                    .append(lines[i - 1])
                    .append('\n');
        }
        return out.toString().stripTrailing();
    }
}
