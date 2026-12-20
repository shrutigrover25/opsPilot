package com.example.opspilot.demo.logging;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.ObjectMapper;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.UnsynchronizedAppenderBase;

/**
 * Ships log events to opsPilot in batches. Logging never blocks the app: events go into a
 * bounded queue and a background thread posts them; if the queue is full, events are dropped.
 */
public class HttpLogAppender extends UnsynchronizedAppenderBase<ILoggingEvent> {

    private static final int MAX_BATCH = 200;

    private String url;
    private String apiKey = "";
    private String service = "app";
    private int queueSize = 10_000;
    private long flushIntervalMs = 1000;

    private final ObjectMapper json = new ObjectMapper();
    private BlockingQueue<Map<String, Object>> queue;
    private HttpClient http;
    private Thread sender;
    private volatile boolean running;

    @Override
    public void start() {
        if (url == null || url.isBlank()) {
            addWarn("HttpLogAppender has no url, it will stay off");
            return;
        }
        queue = new ArrayBlockingQueue<>(queueSize);
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        running = true;
        sender = new Thread(this::sendLoop, "copilot-log-shipper");
        sender.setDaemon(true);
        sender.start();
        super.start();
    }

    @Override
    public void stop() {
        running = false;
        if (sender != null) {
            sender.interrupt();
        }
        flush();
        super.stop();
    }

    @Override
    protected void append(ILoggingEvent event) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("service", service);
        e.put("timestamp", Instant.ofEpochMilli(event.getTimeStamp()).toString());
        e.put("level", event.getLevel().toString());
        e.put("logger", event.getLoggerName());
        e.put("thread", event.getThreadName());
        e.put("message", event.getFormattedMessage());
        Map<String, String> mdc = event.getMDCPropertyMap();
        if (mdc != null && mdc.containsKey("traceId")) {
            e.put("traceId", mdc.get("traceId"));
        }
        IThrowableProxy throwable = event.getThrowableProxy();
        if (throwable != null) {
            e.put("stackTrace", ThrowableProxyUtil.asString(throwable));
        }
        queue.offer(e);
    }

    private void sendLoop() {
        while (running) {
            try {
                Map<String, Object> first = queue.poll(flushIntervalMs, TimeUnit.MILLISECONDS);
                if (first != null) {
                    List<Map<String, Object>> batch = new ArrayList<>();
                    batch.add(first);
                    queue.drainTo(batch, MAX_BATCH - 1);
                    post(batch);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void flush() {
        if (queue == null) {
            return;
        }
        List<Map<String, Object>> batch = new ArrayList<>();
        queue.drainTo(batch, MAX_BATCH);
        if (!batch.isEmpty()) {
            post(batch);
        }
    }

    private void post(List<Map<String, Object>> batch) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header("X-Api-Key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(batch)))
                    .build();
            HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() >= 300) {
                addWarn("opsPilot answered " + response.statusCode());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            // never log through SLF4J here, it would loop back into this appender
            addWarn("Could not ship " + batch.size() + " log events: " + e.getMessage());
        }
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public void setService(String service) {
        this.service = service;
    }

    public void setQueueSize(int queueSize) {
        this.queueSize = queueSize;
    }

    public void setFlushIntervalMs(long flushIntervalMs) {
        this.flushIntervalMs = flushIntervalMs;
    }
}
