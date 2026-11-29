package com.urlshorter.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.urlshorter.dto.ErrorResponse;
import com.urlshorter.service.AuditService;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Per-IP token-bucket rate limiting protecting costly AI endpoints and link creation.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private final boolean enabled;
    private final long aiLimitPerMinute;
    private final long shortenLimitPerMinute;
    private final long redirectLimitPerMinute;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterAccess(Duration.ofMinutes(10))
            .build();

    public RateLimitFilter(
            boolean enabled,
            long aiLimitPerMinute,
            long shortenLimitPerMinute,
            long redirectLimitPerMinute,
            ObjectMapper objectMapper) {
        this(enabled, aiLimitPerMinute, shortenLimitPerMinute, redirectLimitPerMinute, objectMapper, null);
    }

    @Autowired
    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.ai-requests-per-minute:20}") long aiLimitPerMinute,
            @Value("${app.rate-limit.shorten-requests-per-minute:40}") long shortenLimitPerMinute,
            @Value("${app.rate-limit.redirect-requests-per-minute:240}") long redirectLimitPerMinute,
            ObjectMapper objectMapper,
            @Autowired(required = false) AuditService auditService) {
        this.enabled = enabled;
        this.aiLimitPerMinute = aiLimitPerMinute;
        this.shortenLimitPerMinute = shortenLimitPerMinute;
        this.redirectLimitPerMinute = redirectLimitPerMinute;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || "/api/ai/status".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String tier = resolveTier(request.getMethod(), request.getRequestURI());
        if (tier == null) {
            filterChain.doFilter(request, response);
            return;
        }

        long capacity = limitForTier(tier);
        String clientIp = request.getRemoteAddr();
        Bucket bucket = buckets.get(tier + ":" + clientIp, k -> createBucket(capacity));

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));

        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }

        long waitSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
        log.warn("Rate limit exceeded tier={} ip={} method={} path={} retryAfter={}s",
                tier, clientIp, request.getMethod(), request.getRequestURI(), waitSeconds);
        if (auditService != null) {
            auditService.record(
                    "RATE_LIMIT_EXCEEDED",
                    "BLOCKED",
                    null,
                    null,
                    "ENDPOINT",
                    request.getMethod() + " " + request.getRequestURI(),
                    clientIp,
                    "tier=" + tier + " retryAfter=" + waitSeconds + "s");
        }
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", String.valueOf(waitSeconds));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse error = new ErrorResponse(
                "Rate limit exceeded for " + tier + " requests. Retry in " + waitSeconds + "s.",
                Instant.now());
        objectMapper.writeValue(response.getWriter(), error);
    }

    private String resolveTier(String method, String path) {
        if (path.startsWith("/api/ai/") && "POST".equalsIgnoreCase(method)) {
            return "ai";
        }
        if ("/api/urls".equals(path) && "POST".equalsIgnoreCase(method)) {
            return "shorten";
        }
        if ("GET".equalsIgnoreCase(method) && !path.startsWith("/api/")) {
            return "redirect";
        }
        return null;
    }

    private long limitForTier(String tier) {
        return switch (tier) {
            case "ai" -> aiLimitPerMinute;
            case "shorten" -> shortenLimitPerMinute;
            default -> redirectLimitPerMinute;
        };
    }

    private Bucket createBucket(long capacityPerMinute) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacityPerMinute)
                .refillGreedy(capacityPerMinute, Duration.ofMinutes(1))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }
}
