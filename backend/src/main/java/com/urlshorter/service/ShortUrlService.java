package com.urlshorter.service;

import com.urlshorter.dto.PagedUrlResponse;
import com.urlshorter.dto.ShortUrlResponse;
import com.urlshorter.exception.DuplicateSlugException;
import com.urlshorter.exception.InvalidUrlException;
import com.urlshorter.exception.ShortUrlExpiredException;
import com.urlshorter.exception.ShortUrlNotFoundException;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.ShortUrl;
import com.urlshorter.repository.ShortUrlRepository;
import com.urlshorter.service.RedirectCacheService.CachedRedirect;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShortUrlService {

    private static final Logger log = LoggerFactory.getLogger(ShortUrlService.class);
    private static final int MAX_GENERATION_ATTEMPTS = 10;
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{3,32}$");

    private final ShortUrlRepository repository;
    private final ShortCodeGenerator codeGenerator;
    private final ShortUrlMapper mapper;
    private final RedirectCacheService redirectCacheService;
    private final AiLinkService aiLinkService;
    private final ApplicationEventPublisher eventPublisher;
    private final MeterRegistry meterRegistry;
    private final AuditService auditService;
    private final boolean asyncIndexingEnabled;

    public ShortUrlService(
            ShortUrlRepository repository,
            ShortCodeGenerator codeGenerator,
            ShortUrlMapper mapper,
            RedirectCacheService redirectCacheService,
            AiLinkService aiLinkService,
            ApplicationEventPublisher eventPublisher,
            MeterRegistry meterRegistry,
            AuditService auditService,
            @Value("${app.ai.async-indexing:true}") boolean asyncIndexingEnabled) {
        this.repository = repository;
        this.codeGenerator = codeGenerator;
        this.mapper = mapper;
        this.redirectCacheService = redirectCacheService;
        this.aiLinkService = aiLinkService;
        this.eventPublisher = eventPublisher;
        this.meterRegistry = meterRegistry;
        this.auditService = auditService;
        this.asyncIndexingEnabled = asyncIndexingEnabled;
    }

    @Transactional
    public ShortUrlResponse createShortUrl(
            AppUser owner,
            String rawUrl,
            String customSlug,
            Boolean enrichWithAi,
            Instant expiresAt,
            String requestBaseUrl) {
        String normalizedUrl = UrlValidator.normalizeAndValidate(rawUrl);
        if (expiresAt != null && !expiresAt.isAfter(Instant.now())) {
            throw new InvalidUrlException("Expiration time must be in the future.");
        }

        String shortCode = resolveShortCode(customSlug);
        ShortUrl entity = new ShortUrl(shortCode, normalizedUrl, expiresAt, owner);

        boolean shouldEnrich = enrichWithAi == null || enrichWithAi;
        if (shouldEnrich && !asyncIndexingEnabled) {
            aiLinkService.enrichAndIndex(entity, requestBaseUrl);
        }

        ShortUrl saved = repository.save(entity);
        meterRegistry.counter("urlshorter.links.shortened").increment();
        log.info("Created short URL shortCode={} ownerId={} asyncEnrich={} expiresAt={}",
                saved.getShortCode(), owner.getId(), shouldEnrich && asyncIndexingEnabled, expiresAt);
        auditService.record("URL_CREATE", "SUCCESS", owner.getId(), owner.getUsername(),
                "SHORT_URL", saved.getShortCode(), null, "target=" + normalizedUrl);

        if (shouldEnrich && asyncIndexingEnabled) {
            eventPublisher.publishEvent(new ShortUrlCreatedEvent(saved.getId(), requestBaseUrl));
        }

        return mapper.toResponse(saved, requestBaseUrl);
    }

    @Transactional(readOnly = true)
    public PagedUrlResponse getRecentUrls(AppUser owner, int page, int size, String requestBaseUrl) {
        return getRecentUrls(owner, page, size, null, requestBaseUrl);
    }

    @Transactional(readOnly = true)
    public PagedUrlResponse getRecentUrls(
            AppUser owner,
            int page,
            int size,
            String query,
            String requestBaseUrl) {
        int safePage = Math.max(0, page);
        int safeSize = Math.clamp(size, 1, 50);
        PageRequest pageable = PageRequest.of(safePage, safeSize);
        String trimmedQuery = query == null ? null : query.trim();
        Page<ShortUrl> result = (trimmedQuery == null || trimmedQuery.isEmpty())
                ? repository.findAllByOwnerIdOrderByCreatedAtDescIdDesc(owner.getId(), pageable)
                : repository.searchPagedByOwnerAndKeyword(owner.getId(), trimmedQuery, pageable);
        List<ShortUrlResponse> items = result.getContent().stream()
                .map(entry -> mapper.toResponse(entry, requestBaseUrl))
                .toList();
        return new PagedUrlResponse(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional
    public ShortUrlResponse updateShortUrl(
            AppUser owner,
            String shortCode,
            String newOriginalUrl,
            Instant newExpiresAt,
            Boolean clearExpiration,
            String requestBaseUrl) {
        ShortUrl entity = findOwnedShortUrl(owner, shortCode);
        String updatedUrl = entity.getOriginalUrl();
        if (newOriginalUrl != null && !newOriginalUrl.isBlank()) {
            updatedUrl = UrlValidator.normalizeAndValidate(newOriginalUrl);
        }

        Instant updatedExpiry = entity.getExpiresAt();
        if (Boolean.TRUE.equals(clearExpiration)) {
            updatedExpiry = null;
        } else if (newExpiresAt != null) {
            if (!newExpiresAt.isAfter(Instant.now())) {
                throw new InvalidUrlException("Expiration time must be in the future.");
            }
            updatedExpiry = newExpiresAt;
        }

        entity.updateDestination(updatedUrl, updatedExpiry);
        ShortUrl saved = repository.save(entity);
        redirectCacheService.evict(shortCode);
        meterRegistry.counter("urlshorter.links.updated").increment();
        log.info("Updated short URL shortCode={} ownerId={} expiresAt={}",
                shortCode, owner.getId(), updatedExpiry);
        auditService.record("URL_UPDATE", "SUCCESS", owner.getId(), owner.getUsername(),
                "SHORT_URL", shortCode, null, "target=" + updatedUrl);
        return mapper.toResponse(saved, requestBaseUrl);
    }

    @Transactional(readOnly = true)
    public ShortUrlResponse getUrlDetails(AppUser owner, String shortCode, String requestBaseUrl) {
        ShortUrl entity = findOwnedShortUrl(owner, shortCode);
        return mapper.toResponse(entity, requestBaseUrl);
    }

    @Transactional
    public URI resolveOriginalUrl(String shortCode) {
        CachedRedirect cached;
        try {
            cached = redirectCacheService.getRedirectTarget(shortCode);
        } catch (ShortUrlNotFoundException ex) {
            meterRegistry.counter("urlshorter.redirects", "outcome", "not_found").increment();
            throw ex;
        }
        if (cached.expiresAt() != null && !cached.expiresAt().isAfter(Instant.now())) {
            meterRegistry.counter("urlshorter.redirects", "outcome", "expired").increment();
            log.warn("Expired redirect attempted shortCode={}", shortCode);
            throw new ShortUrlExpiredException(shortCode);
        }
        repository.incrementClickCount(shortCode);
        meterRegistry.counter("urlshorter.redirects", "outcome", "hit").increment();
        log.debug("Resolved redirect shortCode={}", shortCode);
        return URI.create(cached.originalUrl());
    }

    @Transactional
    public void deleteShortUrl(AppUser owner, String shortCode) {
        ShortUrl entity = findOwnedShortUrl(owner, shortCode);
        repository.delete(entity);
        redirectCacheService.evict(shortCode);
        aiLinkService.removeFromVectorStore(shortCode);
        log.info("Deleted short URL shortCode={} ownerId={}", shortCode, owner.getId());
        auditService.record("URL_DELETE", "SUCCESS", owner.getId(), owner.getUsername(),
                "SHORT_URL", shortCode, null, "Deleted short URL");
    }

    @Transactional
    public int purgeExpiredLinks() {
        List<ShortUrl> expired = repository.findAllByExpiresAtBefore(Instant.now());
        if (expired.isEmpty()) {
            return 0;
        }
        for (ShortUrl item : expired) {
            redirectCacheService.evict(item.getShortCode());
            aiLinkService.removeFromVectorStore(item.getShortCode());
        }
        repository.deleteAll(expired);
        meterRegistry.counter("urlshorter.links.expired_purged").increment(expired.size());
        auditService.record("URL_EXPIRED_PURGE", "SUCCESS", null, "system",
                "SHORT_URL", "batch", "system", "purgedCount=" + expired.size());
        return expired.size();
    }

    private ShortUrl findOwnedShortUrl(AppUser owner, String shortCode) {
        ShortUrl entity = repository.findByShortCode(shortCode)
                .orElseThrow(() -> new ShortUrlNotFoundException(shortCode));
        if (entity.getOwner() == null || !entity.getOwner().getId().equals(owner.getId())) {
            log.warn("Access denied shortCode={} requesterId={}", shortCode, owner.getId());
            auditService.record("URL_ACCESS_DENIED", "DENIED", owner.getId(), owner.getUsername(),
                    "SHORT_URL", shortCode, null, "Cross-user ownership check failed");
            throw new AccessDeniedException("You do not have permission to access short URL: " + shortCode);
        }
        return entity;
    }

    private String resolveShortCode(String customSlug) {
        if (customSlug == null || customSlug.isBlank()) {
            return generateUniqueCode();
        }
        String trimmed = customSlug.trim();
        if (!SLUG_PATTERN.matcher(trimmed).matches() || codeGenerator.isReserved(trimmed)) {
            throw new InvalidUrlException(
                    "Custom slug must be 3-32 characters using only letters, numbers, '-' or '_'.");
        }
        if (repository.existsByShortCode(trimmed)) {
            throw new DuplicateSlugException(trimmed);
        }
        return trimmed;
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            String candidate = codeGenerator.generate();
            if (!repository.existsByShortCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique short code. Please retry.");
    }
}
