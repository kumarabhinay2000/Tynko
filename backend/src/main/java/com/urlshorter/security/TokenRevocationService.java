package com.urlshorter.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.urlshorter.model.RevokedToken;
import com.urlshorter.repository.RevokedTokenRepository;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tracks revoked JWT token IDs (jti) for server-side logout invalidation.
 */
@Service
public class TokenRevocationService {

    private final RevokedTokenRepository repository;
    private final Cache<String, Boolean> revokedCache = Caffeine.newBuilder()
            .maximumSize(50_000)
            .expireAfterWrite(Duration.ofHours(24))
            .build();

    public TokenRevocationService(RevokedTokenRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void revoke(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        Instant expiry = expiresAt != null ? expiresAt : Instant.now().plus(Duration.ofHours(24));
        revokedCache.put(jti, Boolean.TRUE);
        if (!repository.existsById(jti)) {
            repository.save(new RevokedToken(jti, expiry));
        }
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        Boolean cached = revokedCache.getIfPresent(jti);
        if (cached != null) {
            return cached;
        }
        boolean exists = repository.existsById(jti);
        if (exists) {
            revokedCache.put(jti, Boolean.TRUE);
        }
        return exists;
    }

    @Transactional
    public int purgeExpiredTokens() {
        return repository.deleteByExpiresAtBefore(Instant.now());
    }
}
