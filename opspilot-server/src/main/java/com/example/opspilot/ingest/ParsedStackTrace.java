package com.example.opspilot.ingest;

import java.util.List;
import java.util.function.Predicate;

/**
 * An exception and its "Caused by" chain, outermost first.
 */
public record ParsedStackTrace(List<ExceptionInfo> chain) {

    public record ExceptionInfo(String type, String message, List<StackFrame> frames) {

        public String simpleType() {
            return type.substring(type.lastIndexOf('.') + 1);
        }
    }

    public ExceptionInfo outermost() {
        return chain.get(0);
    }

    /** The deepest "Caused by", which is where the error actually started. */
    public ExceptionInfo rootCause() {
        return chain.get(chain.size() - 1);
    }

    /**
     * Frames of the root cause that belong to the application, falling back to the
     * outer exceptions when the root cause was thrown entirely inside a library.
     */
    public List<StackFrame> inAppFrames(Predicate<StackFrame> isInApp) {
        for (int i = chain.size() - 1; i >= 0; i--) {
            List<StackFrame> frames = chain.get(i).frames().stream().filter(isInApp).toList();
            if (!frames.isEmpty()) {
                return frames;
            }
        }
        return List.of();
    }
}
