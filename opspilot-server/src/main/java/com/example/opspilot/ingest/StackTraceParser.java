package com.example.opspilot.ingest;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the text form of a Java stack trace (what {@code Throwable.printStackTrace()}
 * and Logback print) into a chain of exceptions with their frames.
 */
public final class StackTraceParser {

    // "com.foo.Bar$Inner.method(Bar.java:42)", "...(Native Method)", "...(Unknown Source)",
    // optionally prefixed by a class loader and/or module like "java.base/" or "app//".
    private static final Pattern FRAME = Pattern.compile(
            "^\\s*at\\s+(?:[\\w.$-]*(?:@[\\w.-]+)?/)*([\\w.$<>]+)\\.([\\w$<>\\-]+)\\(([^)]*)\\)");
    private static final Pattern HEADER = Pattern.compile(
            "^\\s*(?:Caused by:\\s*|Suppressed:\\s*)?([a-zA-Z_$][\\w$]*(?:\\.[a-zA-Z_$][\\w$]*)+)(?::\\s?(.*))?$");

    private StackTraceParser() {
    }

    public static ParsedStackTrace parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("stack trace is empty");
        }
        List<ParsedStackTrace.ExceptionInfo> chain = new ArrayList<>();
        String type = null;
        StringBuilder message = null;
        List<StackFrame> frames = new ArrayList<>();
        boolean inSuppressed = false;

        for (String line : text.split("\\R")) {
            if (line.isBlank() || line.trim().startsWith("...")) {
                continue;
            }
            Matcher frame = FRAME.matcher(line);
            if (frame.find()) {
                if (type != null && !inSuppressed) {
                    frames.add(toFrame(frame));
                }
                continue;
            }
            String trimmed = line.trim();
            boolean causedBy = trimmed.startsWith("Caused by:");
            boolean suppressed = trimmed.startsWith("Suppressed:");
            Matcher header = HEADER.matcher(trimmed);
            if ((type == null || causedBy || suppressed) && header.matches()) {
                if (suppressed) {
                    inSuppressed = true;
                    continue;
                }
                if (type != null) {
                    chain.add(new ParsedStackTrace.ExceptionInfo(type, clean(message), List.copyOf(frames)));
                }
                inSuppressed = false;
                type = header.group(1);
                message = new StringBuilder(header.group(2) == null ? "" : header.group(2));
                frames = new ArrayList<>();
            } else if (type != null && frames.isEmpty() && message != null) {
                // multi-line exception message, before the first frame
                message.append('\n').append(line);
            }
        }
        if (type == null) {
            throw new IllegalArgumentException("no exception header found in stack trace");
        }
        chain.add(new ParsedStackTrace.ExceptionInfo(type, clean(message), List.copyOf(frames)));
        return new ParsedStackTrace(chain);
    }

    private static StackFrame toFrame(Matcher m) {
        String location = m.group(3);
        String file = null;
        int line = -1;
        int colon = location.lastIndexOf(':');
        if (colon > 0) {
            file = location.substring(0, colon);
            try {
                line = Integer.parseInt(location.substring(colon + 1).trim());
            } catch (NumberFormatException ignored) {
                file = location;
            }
        } else if (!location.equals("Native Method") && !location.equals("Unknown Source")) {
            file = location;
        }
        return new StackFrame(m.group(1), m.group(2), file, line);
    }

    private static String clean(StringBuilder message) {
        if (message == null) {
            return null;
        }
        String s = message.toString().trim();
        return s.isEmpty() ? null : s;
    }
}
