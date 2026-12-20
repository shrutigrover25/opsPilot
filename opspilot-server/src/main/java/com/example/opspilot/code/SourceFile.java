package com.example.opspilot.code;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class SourceFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String service;

    /** Fully qualified name of the top-level class, e.g. com.acme.shop.OrderService. */
    @Column(nullable = false)
    private String className;

    @Column(nullable = false)
    private String path;

    @Column(nullable = false)
    private String content;

    @Column(nullable = false)
    private Instant indexedAt;

    protected SourceFile() {
    }

    public SourceFile(String service, String className, String path, String content, Instant indexedAt) {
        this.service = service;
        this.className = className;
        this.path = path;
        this.content = content;
        this.indexedAt = indexedAt;
    }

    public Long getId() {
        return id;
    }

    public String getService() {
        return service;
    }

    public String getClassName() {
        return className;
    }

    public String getPath() {
        return path;
    }

    public String getContent() {
        return content;
    }

    public Instant getIndexedAt() {
        return indexedAt;
    }
}
