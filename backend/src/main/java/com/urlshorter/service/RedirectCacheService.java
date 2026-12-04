package com.urlshorter.service;

import com.urlshorter.exception.ShortUrlNotFoundException;
import com.urlshorter.model.ShortUrl;
import com.urlshorter.repository.ShortUrlRepository;
import java.io.Serializable;
import java.time.Instant;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dedicated caching boundary so Spring AOP intercepts redirect lookups and cache evictions.
 */
@Service
public class RedirectCacheService {

    private final ShortUrlRepository repository;

    public RedirectCacheService(ShortUrlRepository repository) {
        this.repository = repository;
    }

    public record CachedRedirect(String originalUrl, Instant expiresAt) implements Serializable {
    }

    @Cacheable(cacheNames = "urlRedirects", key = "#shortCode")
    @Transactional(readOnly = true)
    public CachedRedirect getRedirectTarget(String shortCode) {
        ShortUrl entity = repository.findByShortCode(shortCode)
                .orElseThrow(() -> new ShortUrlNotFoundException(shortCode));
        return new CachedRedirect(entity.getOriginalUrl(), entity.getExpiresAt());
    }

    @CacheEvict(cacheNames = "urlRedirects", key = "#shortCode")
    public void evict(String shortCode) {
        // Cache entry evicted via annotation.
    }
}
