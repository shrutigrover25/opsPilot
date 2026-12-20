package com.example.opspilot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.example.opspilot.alert.Alert;
import com.example.opspilot.code.CodeIndexService;
import com.example.opspilot.config.AiComponents;
import com.example.opspilot.incident.AnalysisStatus;
import com.example.opspilot.incident.IncidentEvent;
import com.example.opspilot.incident.IncidentRepository;
import com.example.opspilot.incident.IncidentStatus;
import com.example.opspilot.ingest.IngestResult;
import com.example.opspilot.web.IncidentDetail;
import com.example.opspilot.web.IncidentSummary;

class IncidentFlowIntegrationTest extends IntegrationTest {

    private static final Path DEMO_SOURCE = Path.of("../demo-shop/src/main/java");
    private static final String ORDER_PKG = "com/example/opspilot/demo/order/";
    private static boolean indexed;

    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired IncidentRepository incidents;
    @Autowired CodeIndexService codeIndex;
    @Autowired AiComponents ai;
    @Autowired TestAiConfig.FakeChatModel chat;
    @Autowired TestAiConfig.RecordingNotifier notifier;

    @BeforeEach
    void setUp() {
        if (!indexed) {
            codeIndex.indexFolder("demo-shop", DEMO_SOURCE);
            indexed = true;
        }
        jdbc.execute("truncate incident cascade");
        jdbc.execute("truncate analysis");
        chat.prompts.clear();
        chat.answer = TestAiConfig.ANSWER;
        notifier.alerts.clear();
    }

    @Test
    void newErrorIsGroupedAnalysedWithTheFailingCodeAndAlerted() {
        IngestResult result = ingest(
                info("Building summary for order 103"),
                info("Order 103 belongs to customer 3"),
                error(npeTrace(0)));

        assertThat(result).isEqualTo(new IngestResult(3, 1, 1, 0));
        Long id = onlyIncident().id();

        await().atMost(Duration.ofSeconds(10)).until(() -> notifier.alerts.size() == 1);
        IncidentDetail detail = detail(id);
        assertThat(detail.incident().exceptionType()).isEqualTo("java.lang.NullPointerException");
        assertThat(detail.incident().culprit()).isEqualTo("DeliveryEstimator.estimate:" + line("DeliveryEstimator.java", "address.city()"));
        assertThat(detail.incident().analysisStatus()).isEqualTo(AnalysisStatus.DONE);
        assertThat(detail.occurrences().get(0).recentLogs())
                .contains("Building summary for order 103").contains("Order 103 belongs to customer 3");
        assertThat(detail.analyses().get(0).confidence()).isEqualTo("HIGH");
        assertThat(detail.analyses().get(0).evidence()).contains("DeliveryEstimator.java");

        // The model saw the exact failing line, its caller and the logs.
        String prompt = chat.prompts.get(0).getInstructions().stream().map(Message::getText).reduce("", String::concat);
        assertThat(prompt)
                .contains("→ " + line("DeliveryEstimator.java", "address.city()") + " | ")
                .contains("String city = address.city().toLowerCase();")
                .contains("deliveryEstimator.estimate(customer.address())")
                .contains("Order 103 belongs to customer 3")
                .contains("Find the root cause");

        Alert alert = notifier.alerts.get(0);
        assertThat(alert.reason()).isEqualTo(IncidentEvent.Type.NEW);
        assertThat(alert.summary()).isEqualTo("Order summary crashes for customers without an address");
        assertThat(alert.link()).isEqualTo("http://copilot.test/#/incidents/" + id);
    }

    @Test
    void repeatsAreGroupedAndASpikeAlertsOnceInsideTheCooldown() {
        ingest(error(npeTrace(0)));
        await().until(() -> notifier.alerts.size() == 1);

        // same bug after an unrelated edit moved the lines: still one incident
        for (int i = 0; i < 6; i++) {
            ingest(error(npeTrace(i % 2 == 0 ? 3 : 0)));
        }

        IncidentSummary incident = onlyIncident();
        assertThat(incident.occurrences()).isEqualTo(7);
        assertThat(chat.prompts).hasSize(1);
        // NEW alert was just sent, so the spike is inside the cooldown and stays quiet
        await().during(Duration.ofMillis(500)).until(() -> notifier.alerts.size() == 1);

        jdbc.update("update incident set last_alerted_at = now() - interval '2 hours'");
        ingest(error(npeTrace(0)));
        ingest(error(npeTrace(0)));
        await().atMost(Duration.ofSeconds(5)).until(() -> notifier.alerts.size() == 2);
        await().during(Duration.ofMillis(500)).until(() -> notifier.alerts.size() == 2);
        assertThat(notifier.alerts.get(1).reason()).isEqualTo(IncidentEvent.Type.SPIKE);
    }

    @Test
    void resolvedIncidentThatHappensAgainIsARegression() {
        ingest(error(npeTrace(0)));
        Long id = onlyIncident().id();
        await().until(() -> notifier.alerts.size() == 1);

        ResponseEntity<IncidentSummary> resolved = http.postForEntity("/api/v1/incidents/{id}/resolve", null, IncidentSummary.class, id);
        assertThat(resolved.getBody().status()).isEqualTo(IncidentStatus.RESOLVED);

        ingest(error(npeTrace(0)));

        await().until(() -> notifier.alerts.size() == 2);
        assertThat(notifier.alerts.get(1).reason()).isEqualTo(IncidentEvent.Type.REGRESSION);
        assertThat(incidents.findById(id).orElseThrow().getStatus()).isEqualTo(IncidentStatus.OPEN);
        await().until(() -> chat.prompts.size() == 2);
    }

    @Test
    void parallelFirstOccurrencesCreateExactlyOneIncident() throws Exception {
        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<IngestResult>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return ingest(error(npeTrace(0)));
            }));
        }
        start.countDown();
        int created = 0;
        for (Future<IngestResult> f : results) {
            created += f.get().newIncidents();
        }
        pool.shutdown();

        assertThat(created).isEqualTo(1);
        assertThat(onlyIncident().occurrences()).isEqualTo(threads);
        await().until(() -> notifier.alerts.size() >= 1);
        await().during(Duration.ofMillis(500)).until(() ->
                notifier.alerts.stream().filter(a -> a.reason() == IncidentEvent.Type.NEW).count() == 1);
    }

    @Test
    void whenTheModelAnswersNonsenseTheAlertStillGoesOut() {
        chat.answer = "I am not sure, sorry!";

        ingest(error(npeTrace(0)));

        await().until(() -> notifier.alerts.size() == 1);
        assertThat(notifier.alerts.get(0).summary()).isNull();
        assertThat(onlyIncident().analysisStatus()).isEqualTo(AnalysisStatus.FAILED);
    }

    @Test
    void differentBugsBecomeDifferentIncidents() {
        String emi = """
                java.lang.ArithmeticException: Non-terminating decimal expansion; no exact representable decimal result.
                \tat java.base/java.math.BigDecimal.divide(BigDecimal.java:1780)
                \tat com.example.opspilot.demo.pricing.PricingService.emi(PricingService.java:%d)
                \tat com.example.opspilot.demo.pricing.PricingController.emi(PricingController.java:23)
                """.formatted(line("../pricing/PricingService.java", "payable.divide"));

        ingest(error(npeTrace(0)), error(emi), info("unrelated"), error("not a stack trace at all"));

        assertThat(http.getForObject("/api/v1/incidents", Map.class).get("total")).isEqualTo(2);
    }

    @Test
    void ingestNeedsTheApiKey() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> response = http.exchange("/api/v1/logs", HttpMethod.POST,
                new HttpEntity<>(List.of(info("hi")), headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void invalidEventsAreRejected() {
        ResponseEntity<String> response = http.exchange("/api/v1/logs", HttpMethod.POST,
                withKey(List.of(Map.of("level", "ERROR"))), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void indexedCodeIsSearchableByService() {
        List<Document> hits = ai.vectorStore().orElseThrow().similaritySearch(SearchRequest.builder()
                .query("NullPointerException address city delivery estimate")
                .topK(3)
                .build());

        assertThat(hits).isNotEmpty();
        assertThat(hits.get(0).getMetadata().get("className"))
                .isEqualTo("com.example.opspilot.demo.order.DeliveryEstimator");
        assertThat(jdbc.queryForObject("select count(*) from source_file where service = 'demo-shop'", Integer.class))
                .isGreaterThan(10);
    }

    // --- helpers ---------------------------------------------------------------------------

    private IngestResult ingest(Map<?, ?>... events) {
        ResponseEntity<IngestResult> response = http.exchange("/api/v1/logs", HttpMethod.POST,
                withKey(List.of(events)), IngestResult.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        return response.getBody();
    }

    private static <T> HttpEntity<T> withKey(T body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Api-Key", "test-key");
        return new HttpEntity<>(body, headers);
    }

    private static Map<String, Object> info(String message) {
        return Map.of("service", "demo-shop", "timestamp", Instant.now().toString(), "level", "INFO",
                "logger", "com.example.opspilot.demo.order.OrderService", "message", message);
    }

    private static Map<String, Object> error(String stackTrace) {
        return Map.of("service", "demo-shop", "timestamp", Instant.now().toString(), "level", "ERROR",
                "logger", "com.example.opspilot.demo.ErrorHandler", "message", "Request failed: GET /orders/103/summary",
                "stackTrace", stackTrace);
    }

    /** A real-looking trace for the demo shop's missing-address bug; lineShift simulates edits. */
    private static String npeTrace(int lineShift) {
        return """
                java.lang.NullPointerException: Cannot invoke "com.example.opspilot.demo.order.Address.city()" because "address" is null
                \tat com.example.opspilot.demo.order.DeliveryEstimator.estimate(DeliveryEstimator.java:%d)
                \tat com.example.opspilot.demo.order.OrderService.summary(OrderService.java:%d)
                \tat com.example.opspilot.demo.order.OrderController.summary(OrderController.java:20)
                \tat java.base/jdk.internal.reflect.DirectMethodHandleAccessor.invoke(DirectMethodHandleAccessor.java:103)
                \tat org.springframework.web.method.support.InvocableHandlerMethod.doInvoke(InvocableHandlerMethod.java:258)
                \tat org.springframework.web.servlet.DispatcherServlet.doDispatch(DispatcherServlet.java:1089)
                """.formatted(line("DeliveryEstimator.java", "address.city()") + lineShift,
                line("OrderService.java", "deliveryEstimator.estimate(") + lineShift);
    }

    private static int line(String file, String needle) {
        try {
            List<String> lines = Files.readAllLines(DEMO_SOURCE.resolve(ORDER_PKG).resolve(file).normalize());
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).contains(needle)) {
                    return i + 1;
                }
            }
            throw new IllegalStateException(needle + " not found in " + file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private IncidentSummary onlyIncident() {
        List<IncidentSummary> all = incidents.findAll().stream()
                .map(i -> http.getForObject("/api/v1/incidents/{id}", IncidentDetail.class, i.getId()).incident())
                .toList();
        assertThat(all).hasSize(1);
        return all.get(0);
    }

    private IncidentDetail detail(Long id) {
        return http.getForObject("/api/v1/incidents/{id}", IncidentDetail.class, id);
    }
}
