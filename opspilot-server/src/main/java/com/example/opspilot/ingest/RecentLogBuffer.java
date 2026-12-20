package com.example.opspilot.ingest;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.example.opspilot.config.CopilotProperties;

/**
 * Keeps the last few log lines of every service in memory, so that when an error arrives
 * the AI also sees what the service was doing just before it.
 */
@Component
public class RecentLogBuffer {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneOffset.UTC);
    private static final int MAX_LINE = 400;

    private final Map<String, Deque<String>> buffers = new ConcurrentHashMap<>();
    private final int capacity;

    public RecentLogBuffer(CopilotProperties properties) {
        this.capacity = properties.getIngest().getRecentLogLines();
    }

    public void append(LogEventRequest event) {
        if (capacity <= 0) {
            return;
        }
        String line = format(event);
        Deque<String> buffer = buffers.computeIfAbsent(event.service(), k -> new ArrayDeque<>());
        synchronized (buffer) {
            buffer.addLast(line);
            while (buffer.size() > capacity) {
                buffer.removeFirst();
            }
        }
    }

    public String snapshot(String service) {
        Deque<String> buffer = buffers.get(service);
        if (buffer == null) {
            return null;
        }
        synchronized (buffer) {
            return buffer.isEmpty() ? null : String.join("\n", buffer);
        }
    }

    private static String format(LogEventRequest e) {
        String logger = e.logger() == null ? "" : e.logger().substring(e.logger().lastIndexOf('.') + 1);
        String message = e.message() == null ? "" : e.message().replace('\n', ' ');
        if (message.length() > MAX_LINE) {
            message = message.substring(0, MAX_LINE) + "...";
        }
        String time = e.timestamp() == null ? "" : TIME.format(e.timestamp()) + " ";
        return time + e.level().toUpperCase() + " " + logger + " - " + message;
    }
}
