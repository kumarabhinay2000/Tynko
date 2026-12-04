package com.urlshorter.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "short_url_vectors")
public class ShortUrlVectorEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String docId;

    @Column(nullable = false, length = 32)
    private String shortCode;

    @Column
    private Long ownerId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String metadataJson;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String embeddingJson;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ShortUrlVectorEntry() {
    }

    public ShortUrlVectorEntry(
            String docId,
            String shortCode,
            Long ownerId,
            String content,
            String metadataJson,
            String embeddingJson) {
        this.docId = docId;
        this.shortCode = shortCode;
        this.ownerId = ownerId;
        this.content = content;
        this.metadataJson = metadataJson;
        this.embeddingJson = embeddingJson;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getDocId() {
        return docId;
    }

    public String getShortCode() {
        return shortCode;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getContent() {
        return content;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public String getEmbeddingJson() {
        return embeddingJson;
    }
}
