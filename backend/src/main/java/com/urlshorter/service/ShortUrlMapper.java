package com.urlshorter.service;

import com.urlshorter.dto.ShortUrlResponse;
import com.urlshorter.model.ShortUrl;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ShortUrlMapper {

    private final String configuredBaseUrl;

    public ShortUrlMapper(@Value("${app.base-url:}") String configuredBaseUrl) {
        this.configuredBaseUrl = configuredBaseUrl == null ? "" : configuredBaseUrl.trim();
    }

    public String resolveBaseUrl(String requestBaseUrl) {
        String base = configuredBaseUrl.isEmpty() ? requestBaseUrl : configuredBaseUrl;
        if (base == null) {
            return "";
        }
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    public ShortUrlResponse toResponse(ShortUrl entity, String requestBaseUrl) {
        String baseUrl = resolveBaseUrl(requestBaseUrl);
        return new ShortUrlResponse(
                entity.getShortCode(),
                baseUrl + "/" + entity.getShortCode(),
                entity.getOriginalUrl(),
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.isExpired(),
                entity.getClickCount(),
                entity.getTitle(),
                entity.getSummary(),
                entity.getCategory(),
                parseTags(entity.getTags()),
                entity.getSafetyStatus(),
                entity.isRagIndexed()
        );
    }

    public static List<String> parseTags(String rawTags) {
        if (rawTags == null || rawTags.isBlank()) {
            return List.of();
        }
        return Arrays.stream(rawTags.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }

    public static String joinTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        return tags.stream()
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .limit(6)
                .reduce((a, b) -> a + ", " + b)
                .orElse(null);
    }
}
