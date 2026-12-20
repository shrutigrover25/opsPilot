package com.example.opspilot.config;

import java.util.Optional;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The AI parts are optional: with AI_PROVIDER=none there is no chat or embedding model, and the
 * app still groups errors and sends alerts. Building the client and the vector store here (instead
 * of relying on Spring AI's auto-configuration) lets the app start either way.
 */
@Component
public class AiComponents {

    /** Must match the vector(768) column in V1__init.sql. */
    public static final int EMBEDDING_DIMENSIONS = 768;

    private final ChatClient chatClient;
    private final VectorStore vectorStore;

    public AiComponents(ObjectProvider<ChatModel> chatModel, ObjectProvider<EmbeddingModel> embeddingModel,
                        JdbcTemplate jdbcTemplate) {
        ChatModel chat = chatModel.getIfUnique();
        this.chatClient = chat == null ? null : ChatClient.builder(chat).build();
        EmbeddingModel embedding = embeddingModel.getIfUnique();
        this.vectorStore = embedding == null ? null : PgVectorStore.builder(jdbcTemplate, embedding)
                .dimensions(EMBEDDING_DIMENSIONS)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .initializeSchema(false)
                .build();
    }

    public Optional<ChatClient> chatClient() {
        return Optional.ofNullable(chatClient);
    }

    public Optional<VectorStore> vectorStore() {
        return Optional.ofNullable(vectorStore);
    }
}
