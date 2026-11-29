# 12 — AI Guardrails, Cost Controls & Known Limitations

This document records operational boundaries, AI safety controls, and architectural trade-offs.

---

## 1. Security & AI Risk Controls

- **Multi-Tenant RAG & Tool Isolation:** Every stored vector chunk carries `ownerId` metadata, `findRelevantLinks` enforces `ownerId` filtering, and chat sessions are scoped to `ownerId:conversationId`.
- **Indirect Prompt Injection Bounds:** `UrlValidator.isPublicFetchTarget` blocks private/loopback/metadata IPs, `analyzeUrl` executes without `@Tool` callbacks, and `askOverLinks` constrains answers strictly to retrieved saved links.
- **Resilience4j Fault Isolation:** Outbound `ChatClient` calls are guarded by `aiRetry` (3 attempts) and `aiCircuitBreaker` (opens at 50% error rate across >= 5 calls in a 10-call window, cooling down `30s`).
- **Rate & Token Controls:** `RateLimitFilter` enforces `20 req/min` on `POST /api/ai/*`, Jsoup body text caps at `6000` chars, `RagAskRequest.topK` is clamped `1..10`, and `similarityThreshold` filters low-relevance chunks (`0.35`).

---

## 2. Known System Limitations

| Area | Current Behavior | Impact / Scale-Out Path |
|---|---|---|
| **Client-Rendered (SPA) Sites** | `WebPageScraperService` uses Jsoup HTTP fetch (no headless browser). | JS-only pages yield minimal text; URL shortening still succeeds via URL/title fallback. |
| **Rate Limiter & Cache Scope** | `RateLimitFilter` and `RedirectCacheService` use in-memory Caffeine per JVM instance. | Effective on single instance; multi-instance horizontal scaling should switch to Redis-backed Bucket4j + Redis cache. |
| **Circuit Breaker Scope** | Resilience4j `CircuitBreaker` state is local to each JVM instance. | Each backend instance tracks upstream LLM health independently. |
| **Embedding Dimension Coupling** | `pgvector` schema fixes `vector(768)` via `AI_EMBEDDING_DIMENSIONS`. | Changing to a model with different dimensions requires recreating `vector_store` and re-indexing links. |
| **Scheduled Cleanup Lock** | `ExpiredLinkCleanupJob` runs `@Scheduled` on every instance. | For multi-instance deployments, add ShedLock so only one instance executes the purge cron per interval. |
| **Proxy IP Header Trust** | `RateLimitFilter` checks `X-Forwarded-For` when present. | Configure trusted proxy forwarding (`server.forward-headers-strategy=framework`) behind load balancers. |
