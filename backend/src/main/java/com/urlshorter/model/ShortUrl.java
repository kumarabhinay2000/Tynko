package com.urlshorter.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "short_urls")
public class ShortUrl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String shortCode;

    @Column(nullable = false, length = 2048)
    private String originalUrl;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column
    private Instant expiresAt;

    @Column(nullable = false)
    private long clickCount;

    @Column(length = 512)
    private String title;

    @Column(length = 2000)
    private String summary;

    @Column(length = 100)
    private String category;

    @Column(length = 500)
    private String tags;

    @Column(length = 32)
    private String safetyStatus;

    @Column(nullable = false)
    private boolean ragIndexed;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private AppUser owner;

    protected ShortUrl() {
    }

    public ShortUrl(String shortCode, String originalUrl) {
        this(shortCode, originalUrl, null, null);
    }

    public ShortUrl(String shortCode, String originalUrl, Instant expiresAt, AppUser owner) {
        this.shortCode = shortCode;
        this.originalUrl = originalUrl;
        this.expiresAt = expiresAt;
        this.owner = owner;
        this.clickCount = 0L;
        this.ragIndexed = false;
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

    public String getShortCode() {
        return shortCode;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired() {
        return expiresAt != null && !expiresAt.isAfter(Instant.now());
    }

    public long getClickCount() {
        return clickCount;
    }

    public String getTitle() {
        return title;
    }

    public String getSummary() {
        return summary;
    }

    public String getCategory() {
        return category;
    }

    public String getTags() {
        return tags;
    }

    public String getSafetyStatus() {
        return safetyStatus;
    }

    public boolean isRagIndexed() {
        return ragIndexed;
    }

    public AppUser getOwner() {
        return owner;
    }

    public void incrementClickCount() {
        this.clickCount++;
    }

    public void updateDestination(String originalUrl, Instant expiresAt) {
        this.originalUrl = originalUrl;
        this.expiresAt = expiresAt;
    }

    public void applyMetadata(
            String title,
            String summary,
            String category,
            String tags,
            String safetyStatus,
            boolean ragIndexed) {
        this.title = title;
        this.summary = summary;
        this.category = category;
        this.tags = tags;
        this.safetyStatus = safetyStatus;
        this.ragIndexed = ragIndexed;
    }
}
