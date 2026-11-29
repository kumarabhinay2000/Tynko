package com.urlshorter.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Runs webpage scraping, AI enrichment, and pgvector indexing asynchronously after DB commit.
 */
@Component
public class AiIndexingListener {

    private final AiLinkService aiLinkService;

    public AiIndexingListener(AiLinkService aiLinkService) {
        this.aiLinkService = aiLinkService;
    }

    @Async("aiTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onShortUrlCreated(ShortUrlCreatedEvent event) {
        aiLinkService.enrichAndIndexById(event.shortUrlId(), event.requestBaseUrl());
    }
}
