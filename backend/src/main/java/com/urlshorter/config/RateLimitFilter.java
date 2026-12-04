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
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Per-IP rate limiting protecting AI, link creation, redirects, and authentication endpoints.
 * Uses atomic Redis counters across instances when Redis is active, with local Bucket4j fallback.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final String WINDOW_SCRIPT_TEXT = """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1]))
            end
            local ttl = redis.call('TTL', KEYS[1])
            return {current, ttl}
            """;

    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> REDIS_WINDOW_SCRIPT =
            new DefaultRedisScript<>(WINDOW_SCRIPT_TEXT, List.class);

    private final boolean enabled;
    private final long aiLimitPerMinute;
    private final long shortenLimitPerMinute;
    private final long redirectLimitPerMinute;
    private final long authLimitPerMinute;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final StringRedisTemplate redisTemplate;
    private final boolean redisEnabled;

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterAccess(Duration.ofMinutes(10))
            .build();

    private record RateCheckResult(boolean allowed, long remainingTokens, long retryAfterSeconds) {
    }

    public RateLimitFilter(
            boolean enabled,
            long aiLimitPerMinute,
            long shortenLimitPerMinute,
            long redirectLimitPerMinute,
            ObjectMapper objectMapper) {
        this(enabled, aiLimitPerMinute, shortenLimitPerMinute, redirectLimitPerMinute, 10L,
                objectMapper, null, null, false);
    }

    public RateLimitFilter(
            boolean enabled,
            long aiLimitPerMinute,
            long shortenLimitPerMinute,
            long redirectLimitPerMinute,
            long authLimitPerMinute,
            ObjectMapper objectMapper) {
        this(enabled, aiLimitPerMinute, shortenLimitPerMinute, redirectLimitPerMinute, authLimitPerMinute,
                objectMapper, null, null, false);
    }

    @Autowired
    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.ai-requests-per-minute:20}") long aiLimitPerMinute,
            @Value("${app.rate-limit.shorten-requests-per-minute:40}") long shortenLimitPerMinute,
            @Value("${app.rate-limit.redirect-requests-per-minute:240}") long redirectLimitPerMinute,
            @Value("${app.rate-limit.auth-requests-per-minute:10}") long authLimitPerMinute,
            ObjectMapper objectMapper,
            @Autowired(required = false) AuditService auditService,
            @Autowired(required = false) StringRedisTemplate redisTemplate,
            @Value("${app.redis.enabled:true}") boolean redisEnabled) {
        this.enabled = enabled;
        this.aiLimitPerMinute = aiLimitPerMinute;
        this.shortenLimitPerMinute = shortenLimitPerMinute;
        this.redirectLimitPerMinute = redirectLimitPerMinute;
        this.authLimitPerMinute = authLimitPerMinute;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
        this.redisTemplate = redisTemplate;
        this.redisEnabled = redisEnabled;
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
        RateCheckResult result = checkRateLimit(tier, clientIp, capacity);
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.remainingTokens()));

        if (result.allowed()) {
            filterChain.doFilter(request, response);
            return;
        }

        long waitSeconds = result.retryAfterSeconds();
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

    private RateCheckResult checkRateLimit(String tier, String clientIp, long capacity) {
        if (redisEnabled && redisTemplate != null) {
            try {
                long minuteBucket = Instant.now().getEpochSecond() / 60L;
                String key = "urlshorter:rl:" + tier + ":" + clientIp + ":" + minuteBucket;
                List<?> raw = redisTemplate.execute(REDIS_WINDOW_SCRIPT, List.of(key), "60");
                if (raw != null && raw.size() >= 2) {
                    long count = ((Number) raw.get(0)).longValue();
                    long ttl = Math.max(1L, ((Number) raw.get(1)).longValue());
                    long remaining = Math.max(0L, capacity - count);
                    return new RateCheckResult(count <= capacity, remaining, ttl);
                }
            } catch (Exception ex) {
                log.warn("Redis rate limit fallback to local bucket for tier={}: {}", tier, ex.getMessage());
            }
        }

        Bucket bucket = buckets.get(tier + ":" + clientIp, k -> createBucket(capacity));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        long waitSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
        return new RateCheckResult(probe.isConsumed(), probe.getRemainingTokens(), waitSeconds);
    }

    private String resolveTier(String method, String path) {
        if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/auth/") && !"/api/auth/logout".equals(path)) {
            return "auth";
        }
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
            case "auth" -> authLimitPerMinute;
            case "ai" -> aiLimitPerMinute;
            case "shorten" -> shortenLimitPerMinute;
            default -> redirectLimitPerMinute;
        };
    }

    private Bucket createBucket(long capacity) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillGreedy(capacity, Duration.ofMinutes(1))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }
}
