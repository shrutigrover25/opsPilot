package com.example.opspilot.code;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.FileSystemUtils;

import com.example.opspilot.config.AiComponents;

/**
 * Reads a service's source code (a local folder or a git repository), stores every class for
 * exact line lookups, and embeds method-level chunks into pgvector for similarity search.
 */
@Service
public class CodeIndexService {

    private static final Logger log = LoggerFactory.getLogger(CodeIndexService.class);
    private static final int EMBED_BATCH = 32;
    private static final long MAX_FILE_BYTES = 512 * 1024;

    private final SourceFileRepository sourceFiles;
    private final VectorStore vectorStore;
    private final GitCloner gitCloner;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final JavaSourceChunker chunker = new JavaSourceChunker();

    public CodeIndexService(SourceFileRepository sourceFiles, AiComponents ai, GitCloner gitCloner,
                            TransactionTemplate tx, Clock clock) {
        this.sourceFiles = sourceFiles;
        // Without an embedding model only the exact line lookup works; similarity search is skipped.
        this.vectorStore = ai.vectorStore().orElse(null);
        this.gitCloner = gitCloner;
        this.tx = tx;
        this.clock = clock;
    }

    public record IndexResult(String service, int files, int chunks, int skipped, long durationMs) {
    }

    public IndexResult indexGit(String service, String gitUrl, String branch) {
        Path checkout = gitCloner.cloneShallow(gitUrl, branch);
        try {
            return indexFolder(service, checkout);
        } finally {
            try {
                FileSystemUtils.deleteRecursively(checkout);
            } catch (IOException e) {
                log.warn("Could not delete checkout {}", checkout, e);
            }
        }
    }

    public IndexResult indexFolder(String service, Path root) {
        long started = System.currentTimeMillis();
        if (!Files.isDirectory(root)) {
            throw new IllegalArgumentException("source folder does not exist: " + root);
        }
        List<ParsedSourceFile> parsed = new ArrayList<>();
        int skipped = 0;
        for (Path file : javaFiles(root)) {
            String relative = root.relativize(file).toString().replace('\\', '/');
            Optional<ParsedSourceFile> result = read(file).flatMap(content -> chunker.parse(relative, content));
            if (result.isPresent()) {
                parsed.add(result.get());
            } else {
                skipped++;
            }
        }

        Instant now = clock.instant();
        tx.executeWithoutResult(status -> {
            sourceFiles.deleteByService(service);
            sourceFiles.flush();
            sourceFiles.saveAll(parsed.stream()
                    .map(p -> new SourceFile(service, p.className(), p.path(), p.content(), now))
                    .toList());
        });

        List<Document> documents = parsed.stream()
                .flatMap(p -> p.chunks().stream())
                .map(chunk -> toDocument(service, chunk))
                .toList();
        if (vectorStore != null) {
            vectorStore.delete(new FilterExpressionBuilder().eq("service", service).build());
            for (int i = 0; i < documents.size(); i += EMBED_BATCH) {
                vectorStore.add(documents.subList(i, Math.min(documents.size(), i + EMBED_BATCH)));
            }
        }

        IndexResult result = new IndexResult(service, parsed.size(), vectorStore == null ? 0 : documents.size(), skipped,
                System.currentTimeMillis() - started);
        log.info("Indexed {}: {} files, {} chunks, {} skipped in {} ms", service, result.files(), result.chunks(),
                result.skipped(), result.durationMs());
        return result;
    }

    private static Document toDocument(String service, CodeChunk chunk) {
        return new Document(chunk.toEmbeddingText(), Map.of(
                "service", service,
                "className", chunk.className(),
                "member", chunk.member() == null ? "" : chunk.member(),
                "path", chunk.path(),
                "startLine", chunk.startLine(),
                "endLine", chunk.endLine()));
    }

    private static List<Path> javaFiles(Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        String s = root.relativize(p).toString().replace('\\', '/');
                        return !s.contains("/test/") && !s.startsWith("test/") && !s.contains("/target/")
                                && !s.contains("/build/") && !s.contains("/.git/") && !s.contains("/node_modules/");
                    })
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Optional<String> read(Path file) {
        try {
            if (Files.size(file) > MAX_FILE_BYTES) {
                return Optional.empty();
            }
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            log.debug("Could not read {}", file, e);
            return Optional.empty();
        }
    }
}
