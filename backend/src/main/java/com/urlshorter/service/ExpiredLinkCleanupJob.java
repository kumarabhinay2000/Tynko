package com.urlshorter.service;

import com.urlshorter.security.TokenRevocationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically removes expired short links, vector entries, and expired revoked JWT records.
 */
@Component
public class ExpiredLinkCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ExpiredLinkCleanupJob.class);

    private final ShortUrlService shortUrlService;
    private final TokenRevocationService tokenRevocationService;

    public ExpiredLinkCleanupJob(ShortUrlService shortUrlService, TokenRevocationService tokenRevocationService) {
        this.shortUrlService = shortUrlService;
        this.tokenRevocationService = tokenRevocationService;
    }

    @Scheduled(cron = "${app.cleanup.expired-cron:0 */30 * * * *}")
    public void cleanupExpiredLinks() {
        int removed = shortUrlService.purgeExpiredLinks();
        if (removed > 0) {
            log.info("Expired link cleanup job removed {} expired short URL(s).", removed);
        }
        int removedTokens = tokenRevocationService.purgeExpiredTokens();
        if (removedTokens > 0) {
            log.info("Purged {} expired JWT revocation record(s).", removedTokens);
        }
    }
}
