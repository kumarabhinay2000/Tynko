# 01 — System Architecture

## Overview

`url-shorter-backend` is an enterprise-ready Spring Boot application combining multi-user URL shortening/redirection with **Spring AI 2.1.0** capabilities:

1. **Multi-User Auth & Ownership** — Stateless JWT authentication (`JJWT` + `BCrypt`), per-user link ownership, and tenant-isolated RAG/tool execution.
2. **Core URL Shortening, Expiry & Cleanup** — Base62 random codes or validated custom slugs backed by PostgreSQL + Flyway (`V1`, `V2`), Caffeine redirect caching, atomic click counters, and `@Scheduled` expired-link cleanup.
3. **AI Link Enrichment & Preview** — Public webpage scraping (`Jsoup` + SSRF DNS guard) + LLM Structured Output (`title`, `summary`, `category`, `tags`, `suggestedSlugs`, `safetyStatus`).
4. **Async RAG Semantic Search & Q&A** — Post-commit `@Async` chunking (`TokenTextSplitter`), embeddings (`EmbeddingModel`), `pgvector` similarity search filtered by `ownerId`, and grounded answers wrapped with Resilience4j.
5. **Persistent Multi-Turn Tool-Calling Assistant** — Spring AI `SessionMemoryAdvisor` backed by JDBC (`AI_SESSION`, `AI_SESSION_EVENT`) + `@Tool` callbacks scoped to the authenticated user.
6. **Production Controls** — `RequestIdFilter` (`X-Request-Id` + `MDC` async propagation), graceful shutdown (`20s`), Bucket4j rate limiting, Actuator, Swagger UI, JaCoCo, and Checkstyle.

## Technology Stack

| Layer | Technology | Version / Artifact |
|---|---|---|
| Language | Java | `27` |
| Web & Security | Spring Boot WebMVC + Security | `4.2.0` (`spring-boot-starter-webmvc`, `security`, `actuator`, `cache`) |
| JWT Auth | JJWT | `0.13.0` (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) |
| Persistence & Migrations | Spring Data JPA, Hibernate, Flyway | `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `flyway-database-postgresql` |
| Caching, Rate Limit & Resilience | Caffeine, Bucket4j, Resilience4j | `caffeine`, `bucket4j_jdk17-core` `8.23.0`, `resilience4j-{retry,circuitbreaker}` `2.4.0` |
| API Documentation | SpringDoc OpenAPI | `springdoc-openapi-starter-webmvc-ui` `3.2.1` |
| AI Orchestration | Spring AI | `2.1.0` (`spring-ai-bom`) |
| LLM & Embedding Starters | Google GenAI, OpenAI, Ollama | `spring-ai-starter-model-{google-genai,google-genai-embedding,openai,ollama}` |
| Vector & Session Storage | PostgreSQL 17 `pgvector` + JDBC Session | `spring-ai-starter-vector-store-pgvector`, `spring-ai-vector-store-advisor`, `spring-ai-session-advisor`, `spring-ai-starter-model-session-jdbc` |
| HTML Extraction | Jsoup | `1.19.1` |
| Code Quality & Coverage | Checkstyle + JaCoCo | `maven-checkstyle-plugin` `3.6.0` (`checkstyle` `14.4.0`), `jacoco-maven-plugin` `0.8.16` |
| Test Database | H2 In-Memory | `com.h2database:h2` (`test` scope) |

## High-Level Component Diagram

```mermaid
flowchart LR
    UI["React + TypeScript Frontend (:5173)"] --> REQ["RequestIdFilter (MDC X-Request-Id)"]
    REQ --> RL["RateLimitFilter (Bucket4j)"]
    RL --> SEC["SecurityConfig + JwtAuthenticationFilter"]
    SEC --> AUTH["AuthController (/api/auth/*)"]
    SEC --> API["Controllers (ShortUrlController, AiController)"]
    SEC --> RED["RedirectController (GET /:shortCode)"]

    subgraph Backend["Spring Boot Backend (:8080 · Graceful Shutdown)"]
        API --> SUS["ShortUrlService"]
        API --> ALS["AiLinkService (Resilience4j Retry + CircuitBreaker)"]
        RED --> SUS
        SUS --> CACHE["RedirectCacheService (Caffeine)"]
        SUS -->|Publishes ShortUrlCreatedEvent| LISTENER["AiIndexingListener (@Async AFTER_COMMIT + MDC)"]
        LISTENER --> ALS
        CRON["ExpiredLinkCleanupJob (@Scheduled)"] --> SUS
        SUS --> REPO["ShortUrlRepository (PostgreSQL)"]
        ALS --> SCRAPE["WebPageScraperService (Jsoup + SSRF Guard)"]
        ALS --> SES["SessionService + SessionMemoryAdvisor (JDBC)"]
        ALS --> TOOLS["LinkAssistantTools (@Tool)"]
        ACT["Actuator & Swagger UI"]
    end

    ALS -->|ChatClient / EmbeddingModel| LLM["Active AI Provider (Gemini / OpenAI / Ollama)"]
    REPO --> PG[("PostgreSQL 17 (users, short_urls, AI_SESSION*)")]
    ALS -->|VectorStore| PGV[("PostgreSQL pgvector (vector_store)")]
```

## Request Lifecycle Highlights

- **Shorten (`POST /api/urls`):** `RateLimitFilter` -> `JwtAuthenticationFilter` -> `ShortUrlService` saves row with `owner` -> commits -> returns `201` -> `AiIndexingListener` runs asynchronously with copied `MDC` `requestId`.
- **Redirect (`GET /{shortCode}`):** Public route -> `RedirectCacheService` (`@Cacheable`) -> checks `expiresAt` (`410 Gone`) -> atomic `incrementClickCount` -> `302 Found`.
- **AI Q&A / Chat (`/api/ai/{ask,chat}`):** Authenticated -> `AiLinkService` filters `pgvector` by `ownerId`, executes LLM calls inside `Retry` + `CircuitBreaker`, persists turns via JDBC `SessionService`, and logs token usage with `requestId`.
