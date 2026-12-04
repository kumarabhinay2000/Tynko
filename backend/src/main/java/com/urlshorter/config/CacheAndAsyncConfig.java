package com.urlshorter.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.urlshorter.exception.AiUnavailableException;
import com.urlshorter.exception.DuplicateSlugException;
import com.urlshorter.exception.InvalidUrlException;
import com.urlshorter.exception.ShortUrlNotFoundException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedRetryMetrics;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.access.AccessDeniedException;

@Configuration
public class CacheAndAsyncConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CacheAndAsyncConfig.class);

    private final ObjectProvider<RedisConnectionFactory> redisConnectionFactoryProvider;
    private final boolean redisEnabled;

    public CacheAndAsyncConfig(
            ObjectProvider<RedisConnectionFactory> redisConnectionFactoryProvider,
            @Value("${app.redis.enabled:true}") boolean redisEnabled) {
        this.redisConnectionFactoryProvider = redisConnectionFactoryProvider;
        this.redisEnabled = redisEnabled;
    }

    @Bean
    @Override
    public CacheManager cacheManager() {
        RedisConnectionFactory redisFactory = redisConnectionFactoryProvider.getIfAvailable();
        if (redisEnabled && redisFactory != null && canPingRedis(redisFactory)) {
            log.info("Configured distributed RedisCacheManager for urlRedirects (10m TTL)");
            RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                    .entryTtl(Duration.ofMinutes(10))
                    .disableCachingNullValues();
            return RedisCacheManager.builder(redisFactory)
                    .cacheDefaults(defaults)
                    .build();
        }

        log.info("Configured local CaffeineCacheManager for urlRedirects (redisEnabled={})", redisEnabled);
        CaffeineCacheManager manager = new CaffeineCacheManager("urlRedirects");
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(Duration.ofMinutes(10))
                .recordStats());
        return manager;
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
                log.warn("Cache GET fallback for cache={} key={}: {}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                log.warn("Cache PUT skipped for cache={} key={}: {}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
                log.warn("Cache EVICT skipped for cache={} key={}: {}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException exception, Cache cache) {
                log.warn("Cache CLEAR skipped for cache={}: {}", cache.getName(), exception.getMessage());
            }
        };
    }

    private boolean canPingRedis(RedisConnectionFactory factory) {
        try (RedisConnection connection = factory.getConnection()) {
            String pong = connection.ping();
            return "PONG".equalsIgnoreCase(pong);
        } catch (Exception ex) {
            log.warn("Redis unavailable at startup, falling back to local Caffeine cache: {}", ex.getMessage());
            return false;
        }
    }

    @Bean(name = "aiTaskExecutor")
    public Executor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("ai-indexer-");
        executor.setTaskDecorator(mdcTaskDecorator());
        executor.initialize();
        return executor;
    }

    private TaskDecorator mdcTaskDecorator() {
        return runnable -> {
            Map<String, String> contextMap = MDC.getCopyOfContextMap();
            return () -> {
                if (contextMap != null) {
                    MDC.setContextMap(contextMap);
                }
                try {
                    runnable.run();
                } finally {
                    MDC.clear();
                }
            };
        };
    }

    @Bean
    public RetryRegistry retryRegistry() {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(500))
                .ignoreExceptions(
                        InvalidUrlException.class,
                        DuplicateSlugException.class,
                        AiUnavailableException.class,
                        ShortUrlNotFoundException.class,
                        AccessDeniedException.class)
                .build();
        return RetryRegistry.of(config);
    }

    @Bean
    public Retry aiRetry(RetryRegistry retryRegistry) {
        return retryRegistry.retry("aiServiceRetry");
    }

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50.0f)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .ignoreExceptions(
                        InvalidUrlException.class,
                        DuplicateSlugException.class,
                        AiUnavailableException.class,
                        ShortUrlNotFoundException.class,
                        AccessDeniedException.class)
                .build();
        return CircuitBreakerRegistry.of(config);
    }

    @Bean
    public CircuitBreaker aiCircuitBreaker(CircuitBreakerRegistry circuitBreakerRegistry) {
        return circuitBreakerRegistry.circuitBreaker("aiServiceBreaker");
    }

    @Bean
    public TaggedCircuitBreakerMetrics taggedCircuitBreakerMetrics(CircuitBreakerRegistry circuitBreakerRegistry) {
        return TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(circuitBreakerRegistry);
    }

    @Bean
    public TaggedRetryMetrics taggedRetryMetrics(RetryRegistry retryRegistry) {
        return TaggedRetryMetrics.ofRetryRegistry(retryRegistry);
    }
}
