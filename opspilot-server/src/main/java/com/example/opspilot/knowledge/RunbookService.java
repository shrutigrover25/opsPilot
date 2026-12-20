package com.example.opspilot.knowledge;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.example.opspilot.config.AiComponents;

@Service
public class RunbookService {

    private final JdbcTemplate jdbc;
    private final VectorStore vectorStore;

    public RunbookService(JdbcTemplate jdbc, AiComponents ai) {
        this.jdbc = jdbc;
        this.vectorStore = ai.vectorStore().orElse(null);
    }

    public RunbookDocument upload(RunbookController.RunbookRequest request) {
        if (request.title() == null || request.title().isBlank()
                || request.content() == null || request.content().isBlank()) {
            throw new IllegalArgumentException("title and content are required");
        }
        Instant now = Instant.now();
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "insert into runbook_document(title, service, content, source, indexed_at) values (?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, request.title());
            ps.setString(2, request.service());
            ps.setString(3, request.content());
            ps.setString(4, request.source());
            ps.setTimestamp(5, Timestamp.from(now));
            return ps;
        }, keys);
        long id = ((Number) keys.getKey()).longValue();
        if (vectorStore != null) {
            List<Document> chunks = new ArrayList<>();
            for (int position = 0; position < request.content().length(); position += 700) {
                int end = Math.min(request.content().length(), position + 800);
                chunks.add(new Document(request.content().substring(position, end),
                        Map.of("knowledgeType", "runbook", "documentId", id,
                                "title", request.title(), "service", request.service() == null ? "" : request.service())));
            }
            vectorStore.add(chunks);
        }
        return new RunbookDocument(id, request.title(), request.service(), request.source(), now);
    }

    public RunbookDocument uploadPdf(MultipartFile file, String title, String service, String source) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("PDF file is required");
        }
        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            String content = new PDFTextStripper().getText(document);
            return upload(new RunbookController.RunbookRequest(
                    title == null || title.isBlank() ? file.getOriginalFilename() : title,
                    service, content, source == null ? file.getOriginalFilename() : source));
        } catch (Exception e) {
            throw new IllegalArgumentException("could not read PDF", e);
        }
    }

    public List<RunbookDocument> list() {
        return jdbc.query("""
                select id, title, service, source, indexed_at
                from runbook_document order by indexed_at desc
                """, (rs, rowNum) -> document(rs));
    }

    public List<RunbookSearchResult> search(String query, int limit) {
        if (vectorStore == null) {
            return List.of();
        }
        return vectorStore.similaritySearch(SearchRequest.builder().query(query).topK(limit).build())
                .stream()
                .filter(d -> "runbook".equals(d.getMetadata().get("knowledgeType")))
                .map(d -> new RunbookSearchResult(((Number) d.getMetadata().get("documentId")).longValue(),
                        String.valueOf(d.getMetadata().get("title")), d.getText(), 0))
                .toList();
    }

    private RunbookDocument document(ResultSet rs) throws java.sql.SQLException {
        return new RunbookDocument(rs.getLong("id"), rs.getString("title"), rs.getString("service"),
                rs.getString("source"), rs.getTimestamp("indexed_at").toInstant());
    }
}
