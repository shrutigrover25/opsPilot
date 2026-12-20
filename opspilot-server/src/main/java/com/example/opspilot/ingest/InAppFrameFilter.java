package com.example.opspilot.ingest;

import java.util.List;
import java.util.function.Predicate;

import org.springframework.stereotype.Component;

import com.example.opspilot.config.CopilotProperties;

/**
 * Decides whether a stack frame is the application's own code or a library/JDK frame.
 * Uses the service's configured packages when present, otherwise a deny list.
 */
@Component
public class InAppFrameFilter {

    private static final List<String> LIBRARY_PREFIXES = List.of(
            "java.", "javax.", "jakarta.", "jdk.", "sun.", "com.sun.", "kotlin.", "scala.",
            "org.springframework.", "org.apache.", "org.hibernate.", "org.eclipse.", "org.junit.",
            "com.fasterxml.", "com.zaxxer.", "io.netty.", "reactor.", "io.micrometer.", "org.postgresql.",
            "ch.qos.logback.", "org.slf4j.", "com.google.", "io.github.resilience4j.", "net.bytebuddy.",
            "org.aspectj.", "feign.", "okhttp3.", "org.flywaydb.", "io.undertow.", "org.mockito.");

    private final CopilotProperties properties;

    public InAppFrameFilter(CopilotProperties properties) {
        this.properties = properties;
    }

    public Predicate<StackFrame> forService(String service) {
        List<String> packages = properties.service(service)
                .map(CopilotProperties.ServiceConfig::getPackages)
                .orElse(List.of());
        if (!packages.isEmpty()) {
            return frame -> !isGenerated(frame) && packages.stream().anyMatch(frame.className()::startsWith);
        }
        return frame -> !isGenerated(frame) && LIBRARY_PREFIXES.stream().noneMatch(frame.className()::startsWith);
    }

    // Spring proxies and lambdas add frames that shift between builds.
    private static boolean isGenerated(StackFrame frame) {
        String c = frame.className();
        return c.contains("$$") || c.contains("$Proxy") || c.contains("$Lambda") || frame.method().startsWith("lambda$");
    }
}
