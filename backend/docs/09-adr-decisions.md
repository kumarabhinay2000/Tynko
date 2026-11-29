# 09 — Architecture Decision Records (ADRs)

## ADR-001: Java 27 + Spring Boot 4.2.0 + Spring AI 2.1.0

- **Decision:** Build the backend with Java 27 `record` DTOs, Spring Boot 4.2.0, and Spring AI 2.1.0.
- **Rationale:** Native compatibility with Spring Boot 4 and unified abstractions (`ChatClient`, `EmbeddingModel`, `VectorStore`, `SessionService`, `@Tool`) across Gemini, OpenAI, and Ollama.

## ADR-002: Dynamic Provider Switching via `AiEnvironmentPostProcessor`

- **Decision:** Include starters for Google GenAI, OpenAI, and Ollama together and isolate active auto-configurations dynamically at startup.
- **Rationale:** Allows switching providers from `.env` without Java code edits while preventing startup crashes when `AI_API_KEY` is blank.

## ADR-003: HTTP `302 Found` + Caffeine Redirect Cache + Atomic Click Counter

- **Decision:** Cache redirect targets in Caffeine (`RedirectCacheService`) and increment clicks via an atomic `@Modifying` JPQL query while returning `302 Found`.
- **Rationale:** Avoids browser `301` caching (preserving analytics), serves redirects fast, and avoids lost click counts under concurrency.

## ADR-004: Flyway Migrations + `ddl-auto: validate` + PostgreSQL 17 `pgvector`

- **Decision:** Manage `short_urls` and `users` via Flyway (`V1`, `V2`) with `ddl-auto: validate`, and store embeddings in `pgvector` (`HNSW`, `COSINE_DISTANCE`).
- **Rationale:** Enforces deterministic schema versioning in production while keeping relational, session, and vector storage inside PostgreSQL.

## ADR-005: Post-Commit `@Async` Indexing + Bucket4j Rate Limiting

- **Decision:** Run webpage scraping and embedding generation asynchronously after DB commit (`@TransactionalEventListener(AFTER_COMMIT)`) and enforce per-IP Bucket4j limits on AI/create endpoints.
- **Rationale:** Keeps `POST /api/urls` latency low and protects LLM API quotas from abuse.

## ADR-006: Stateless JWT Auth + Owner-Scoped RAG Isolation

- **Decision:** Protect `/api/urls/**` and `/api/ai/{analyze,ask,chat}` with stateless HS256 JWTs (`JJWT 0.13.0`) while leaving `GET /{shortCode}` redirects public, and store `ownerId` in both `short_urls` and `pgvector` document metadata.
- **Rationale:** Ensures multi-user link ownership (`403` on cross-user access) and prevents RAG queries from leaking another user's private saved URLs.

## ADR-007: Spring AI 2.1 `SessionMemoryAdvisor` (JDBC) Over Deprecated `ChatMemory`

- **Decision:** Use `SessionMemoryAdvisor` backed by `spring-ai-starter-model-session-jdbc` (`AI_SESSION`, `AI_SESSION_EVENT`) instead of deprecated `MessageChatMemoryAdvisor`/`ChatMemory`.
- **Rationale:** Eliminates deprecation warnings, handles tool-call turns atomically, and persists conversation history across restarts in PostgreSQL.

## ADR-008: Resilience4j + `X-Request-Id` MDC + Graceful Shutdown

- **Decision:** Wrap LLM calls in Resilience4j `Retry` + `CircuitBreaker`, propagate `X-Request-Id` via `RequestIdFilter` + `aiTaskExecutor` `TaskDecorator`, and enable `server.shutdown: graceful`.
- **Rationale:** Improves fault isolation during upstream LLM outages, gives end-to-end log correlation across async boundaries, and drains active requests safely during deployments.
