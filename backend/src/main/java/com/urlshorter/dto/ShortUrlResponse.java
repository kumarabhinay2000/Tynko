package com.urlshorter.dto;

import java.time.Instant;
import java.util.List;

public record ShortUrlResponse(
        String shortCode,
        String shortUrl,
        String originalUrl,
        Instant createdAt,
        Instant expiresAt,
        boolean expired,
        long clickCount,
        String title,
        String summary,
        String category,
        List<String> tags,
        String safetyStatus,
        boolean ragIndexed
) {
}
