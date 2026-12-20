package com.example.opspilot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import com.example.opspilot.alert.Alert;
import com.example.opspilot.alert.Notifier;

/**
 * Replaces the real LLM with deterministic fakes so tests are fast and run offline.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestAiConfig {

    public static final String ANSWER = """
            {
              "summary": "Order summary crashes for customers without an address",
              "rootCause": "DeliveryEstimator.estimate calls address.city() but customer 3 has no address",
              "category": "NULL_HANDLING",
              "suspectFile": "com/example/opspilot/demo/order/DeliveryEstimator.java",
              "suspectMethod": "DeliveryEstimator.estimate",
              "suspectLine": 13,
              "suggestedFix": "Return a default estimate when the address is missing",
              "patch": null,
              "confidence": "HIGH"
            }
            """;

    @Bean
    FakeChatModel fakeChatModel() {
        return new FakeChatModel();
    }

    @Bean
    EmbeddingModel fakeEmbeddingModel() {
        return new HashingEmbeddingModel();
    }

    @Bean
    RecordingNotifier recordingNotifier() {
        return new RecordingNotifier();
    }

    public static class FakeChatModel implements ChatModel {

        public final List<Prompt> prompts = new CopyOnWriteArrayList<>();
        public volatile String answer = ANSWER;

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage(answer))));
        }
    }

    /**
     * Bag-of-words embedding: texts that share identifiers end up close together, which is
     * enough to exercise the vector search without a model.
     */
    public static class HashingEmbeddingModel implements EmbeddingModel {

        private static final int DIMENSIONS = 768;

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            List<Embedding> embeddings = new ArrayList<>();
            for (int i = 0; i < request.getInstructions().size(); i++) {
                embeddings.add(new Embedding(vector(request.getInstructions().get(i)), i));
            }
            return new EmbeddingResponse(embeddings);
        }

        @Override
        public float[] embed(Document document) {
            return vector(document.getText());
        }

        @Override
        public int dimensions() {
            return DIMENSIONS;
        }

        static float[] vector(String text) {
            float[] v = new float[DIMENSIONS];
            for (String token : text.toLowerCase().split("[^a-z0-9]+")) {
                if (token.length() > 2) {
                    v[Math.floorMod(token.hashCode(), DIMENSIONS)] += 1f;
                }
            }
            double norm = 0;
            for (float x : v) {
                norm += x * x;
            }
            if (norm == 0) {
                v[0] = 1f;
                return v;
            }
            float n = (float) Math.sqrt(norm);
            for (int i = 0; i < v.length; i++) {
                v[i] /= n;
            }
            return v;
        }
    }

    public static class RecordingNotifier implements Notifier {

        public final List<Alert> alerts = Collections.synchronizedList(new ArrayList<>());

        @Override
        public String name() {
            return "recording";
        }

        @Override
        public boolean isConfigured() {
            return true;
        }

        @Override
        public void send(Alert alert) {
            alerts.add(alert);
        }
    }
}
