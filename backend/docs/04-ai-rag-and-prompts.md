# 04 — GenAI, RAG, Session Memory & Resilience Design

All AI capabilities use **Spring AI 2.1.0** (`ChatClient`, `ChatModel`, `EmbeddingModel`, `VectorStore`, `SessionService`, `SessionMemoryAdvisor`, `TokenTextSplitter`, `@Tool`) wrapped with **Resilience4j 2.4.0**.

---

## 1. Async Ingestion Pipeline (`POST /api/urls`)

1. `ShortUrlService.createShortUrl` saves the `ShortUrl` linked to `owner` and publishes `ShortUrlCreatedEvent`.
2. `AiIndexingListener` (`@Async("aiTaskExecutor")` + `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`) runs with propagated `MDC` `requestId`.
3. `WebPageScraperService.scrapeSafely` enforces SSRF checks and extracts up to `6000` characters via Jsoup.
4. `ChatClient` generates Structured Output (`StructuredLinkAnalysis`) inside Resilience4j `Retry` + `CircuitBreaker`.
5. `TokenTextSplitter.builder().build()` chunks content and stores embeddings + `shortCode` + `ownerId` metadata into `pgvector`.

---

## 2. Feature #1 — Multi-Tenant RAG Q&A (`POST /api/ai/ask`)

- Searches `VectorStore` with `SearchRequest` filtered by `ownerId`, `topK` (`1..10`, default `4`), and `similarityThreshold` (`0.35`).
- Falls back to `ShortUrlRepository.searchByOwnerAndKeyword(ownerId, query)` if needed.
- Prompts `ChatClient` with retrieved context to cite only matching short URLs and logs token usage.

---

## 3. Feature #2 — AI Link Preview (`POST /api/ai/analyze`)

- Scrapes target URL and returns `LinkAnalysisResponse` (`title`, `summary`, `category`, `tags`, 3 sanitized `suggestedSlugs`, `safetyStatus`, `safetyReason`).

---

## 4. Feature #3 — Persistent Multi-Turn Tool Assistant (`POST /api/ai/chat`)

- Uses **Spring AI 2.1.0's `SessionMemoryAdvisor` + `SessionService` (JDBC)** (replaces deprecated `ChatMemory`/`MessageChatMemoryAdvisor` with zero deprecation warnings).
- Sessions are isolated per user via `scopedSessionId = owner.getId() + ":" + conversationId`.
- Exposes owner-scoped `LinkAssistantTools` (`shortenUrl`, `searchSavedLinks`, `getTopClickedLinks`, `getLinkDetails`).

---

## 5. Resilience4j LLM Fault Tolerance (`CacheAndAsyncConfig`)

- **`aiRetry`:** 3 attempts (`500ms` wait), ignores client validation/auth/not-found exceptions.
- **`aiCircuitBreaker`:** 10-call sliding window, minimum 5 calls, trips OPEN at `50%` failure rate for `30s`, then half-open probe. Open circuits throw `CallNotPermittedException` -> `503 Service Unavailable`.

---

## 6. Scheduled Cleanup & Multi-Provider Switching

- `ExpiredLinkCleanupJob` (`@Scheduled` every 30 minutes) deletes expired links, evicts Caffeine cache, and removes their `pgvector` entries.
- `AiEnvironmentPostProcessor` isolates the active provider (`google-genai`, `openai`, `ollama`) and handles empty `AI_API_KEY` safely on startup.
