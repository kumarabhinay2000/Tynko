# AI URL Shortener — Backend (`url-shorter-backend`)

An enterprise-structured **Java 27 + Spring Boot 4.2 + Spring AI 2.1 + PostgreSQL 17 (`pgvector`)** backend for an AI-powered URL Shortener. It pairs stateless **JWT authentication & multi-user link ownership** with fast cached redirects, **owner-scoped `pgvector` RAG**, **Structured Outputs**, **persistent JDBC `SessionService` `@Tool` calling**, **Resilience4j**, **Flyway**, **Bucket4j rate limiting**, **JaCoCo**, and **Checkstyle**.

---

## Table of Contents

1. [Key Features](#key-features)
2. [Tech Stack & Versions](#tech-stack--versions)
3. [How Everything Works (Architecture)](#how-everything-works-architecture)
4. [Complete Folder & File Structure](#complete-folder--file-structure)
5. [Prerequisites](#prerequisites)
6. [Step-by-Step Local Setup](#step-by-step-local-setup)
7. [Switching AI Providers via `.env` (No Code Changes)](#switching-ai-providers-via-env-no-code-changes)
8. [Configuration Reference (`application.yml`)](#configuration-reference-applicationyml)
9. [REST API Endpoints & Error Codes](#rest-api-endpoints--error-codes)
10. [Quick End-to-End Test Commands](#quick-end-to-end-test-commands)
11. [Database, Flyway, Sessions & `pgvector` Schema](#database-flyway-sessions--pgvector-schema)
12. [Security, Resilience, Tracing & Fault Tolerance](#security-resilience-tracing--fault-tolerance)
13. [Testing, Coverage & Checkstyle (`mvnw verify`)](#testing-coverage--checkstyle-mvnw-verify)
14. [Troubleshooting](#troubleshooting)
15. [Detailed Engineering Docs (`docs/`)](#detailed-engineering-docs-docs)

---

## Key Features

- **Stateless JWT Auth & Multi-User Ownership:** Register/login (`/api/auth/{register,login,me}`) using `BCrypt` + HS256 JWT (`JJWT 0.13.0`). Users can manage and query only their own links (`403 Forbidden` on cross-user access), while `GET /{shortCode}` redirects remain public.
- **Core URL Shortener, Custom Slugs & Expiry:** 7-char Base62 random codes or custom slugs (`3–32` chars), optional `expiresAt` (`410 Gone` when expired), `409 Conflict` duplicate protection, and `@Scheduled` expired-link cleanup (`ExpiredLinkCleanupJob`).
- **Fast `302` Redirects & Caching:** Caffeine cache (`urlRedirects`, 10m TTL) serves target URLs quickly while updating `clickCount` atomically in PostgreSQL.
- **Full CRUD & Pagination:** Paginated listing (`GET /api/urls?page=0&size=10`), details (`GET /api/urls/{shortCode}`), and delete (`DELETE /api/urls/{shortCode}`) with cache eviction + `pgvector` cleanup.
- **Feature #1 — Owner-Scoped RAG Search & Q&A (`POST /api/ai/ask`):** Post-commit `@Async` scraping (`Jsoup` + SSRF guard), `TokenTextSplitter` chunking, `pgvector` (`HNSW` cosine index) filtered by `ownerId`, and grounded answers with cited short URLs.
- **Feature #2 — AI Link Preview & Smart Slugs (`POST /api/ai/analyze`):** Spring AI Structured Outputs generating `title`, `summary`, `category`, `tags`, `safetyStatus`, and 3 URL-safe `suggestedSlugs`.
- **Feature #3 — Persistent Multi-Turn Tool Assistant (`POST /api/ai/chat`):** Spring AI 2.1 `SessionMemoryAdvisor` + `JdbcSessionRepository` (`AI_SESSION`, `AI_SESSION_EVENT`) + user-scoped `@Tool` callbacks (`shortenUrl`, `searchSavedLinks`, `getTopClickedLinks`, `getLinkDetails`).
- **Resilience, Tracing & Quality Gates:** Resilience4j `Retry` + `CircuitBreaker`, `RequestIdFilter` (`X-Request-Id` + async `MDC`), `server.shutdown: graceful`, Bucket4j rate limiting (`429`), Flyway (`V1`, `V2`, `ddl-auto: validate`), Actuator, Swagger UI (`bearerAuth`), JaCoCo, and Checkstyle.

---

## Tech Stack & Versions

| Layer | Technology | Version / Artifact |
|---|---|---|
| Language | Java | `27` |
| Framework & Security | Spring Boot | `4.2.0` (`webmvc`, `security`, `data-jpa`, `validation`, `actuator`, `cache`, `flyway`) |
| JWT Auth | JJWT | `0.13.0` (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) |
| AI Framework | Spring AI | `2.1.0` (`spring-ai-bom`) |
| AI Providers | Google GenAI, OpenAI, Ollama | `spring-ai-starter-model-{google-genai,google-genai-embedding,openai,ollama}` |
| Vector & Session Stores | PostgreSQL 17 `pgvector` + JDBC Session | `spring-ai-starter-vector-store-pgvector`, `spring-ai-vector-store-advisor`, `spring-ai-session-advisor`, `spring-ai-starter-model-session-jdbc` |
| Caching, Rate Limit & Resilience | Caffeine, Bucket4j, Resilience4j | `caffeine`, `bucket4j_jdk17-core` `8.23.0`, `resilience4j-{retry,circuitbreaker,micrometer}` `2.4.0` |
| Observability & Metrics | Actuator, Prometheus, Logback | `spring-boot-starter-actuator`, `micrometer-registry-prometheus`, `logback-spring.xml` (`[requestId]` MDC + gzipped rolling logs) |
| API Docs | SpringDoc OpenAPI | `springdoc-openapi-starter-webmvc-ui` `3.2.1` |
| HTML Scraping | Jsoup | `1.19.1` |
| Quality & Coverage | Checkstyle + JaCoCo | `maven-checkstyle-plugin` `3.6.0` (`checkstyle` `14.4.0`), `jacoco-maven-plugin` `0.8.16` |
| Test Database | H2 In-Memory | `com.h2database:h2` (`test` scope) |

---

## How Everything Works (Architecture)

```mermaid
flowchart LR
    Client["Client / React UI (:5173)"] --> Req["RequestIdFilter (X-Request-Id MDC)"]
    Req --> RL["RateLimitFilter (Bucket4j)"]
    RL --> Sec["SecurityConfig + JwtAuthenticationFilter"]
    Sec --> Auth["AuthController (/api/auth/*)"]
    Sec --> Ctrl["ShortUrlController / AiController / RedirectController"]
    Ctrl --> SUS["ShortUrlService"]
    Ctrl --> ALS["AiLinkService (Resilience4j Retry + CircuitBreaker)"]
    SUS --> Cache["RedirectCacheService (Caffeine)"]
    SUS -->|AFTER_COMMIT + Async MDC| Listener["AiIndexingListener"]
    Listener --> ALS
    Cron["ExpiredLinkCleanupJob (@Scheduled)"] --> SUS
    SUS --> Repo["ShortUrlRepository (PostgreSQL)"]
    ALS --> Scraper["WebPageScraperService (Jsoup + SSRF Guard)"]
    ALS --> Ses["SessionService + SessionMemoryAdvisor (JDBC)"]
    ALS --> Tools["LinkAssistantTools (@Tool)"]
    ALS -->|ChatModel / EmbeddingModel| LLM["Gemini / OpenAI / Ollama"]
    ALS -->|VectorStore| PGV[("PostgreSQL pgvector")]
```

1. **Auth (`/api/auth/register`, `/api/auth/login`):** Validates credentials, hashes passwords with `BCrypt`, and issues an HS256 JWT token.
2. **Shorten (`POST /api/urls`):** Authenticated request -> saves `ShortUrl` with `owner` -> returns `201 Created` immediately -> `AiIndexingListener` runs asynchronously post-commit with copied `MDC` `requestId` to scrape, enrich, and store `pgvector` embeddings tagged with `ownerId`.
3. **Redirect (`GET /{shortCode}`):** Public route -> Caffeine lookup (`RedirectCacheService`) -> rejects expired links (`410 Gone`) -> atomically increments `clickCount` -> returns `302 Found`.
4. **AI Analyze / RAG Ask / Tool Chat (`/api/ai/{analyze,ask,chat}`):** Authenticated -> LLM calls protected by Resilience4j `Retry` + `CircuitBreaker`, `pgvector` filtered by `ownerId`, session history persisted in JDBC `SessionService`, and token usage logged.

---

## Complete Folder & File Structure

```text
backend/
├── pom.xml                                        # Dependencies + Prometheus + JaCoCo + Checkstyle
├── checkstyle.xml                                 # Checkstyle rules for main & test sources
├── mvnw / mvnw.cmd                                # Maven Wrapper
├── deployment/                                    # Docker, Compose, Nginx, K8s, Helm, Jenkins, GitHub Actions, Prometheus/Grafana/Loki/Promtail, Terraform, systemd
├── docs/                                          # Deep-dive docs (01..13 + CHANGELOG.md)
└── src/
    ├── main/
    │   ├── java/com/urlshorter/
    │   │   ├── UrlShorterBackendApplication.java  # @EnableCaching, @EnableAsync, @EnableScheduling
    │   │   ├── config/
    │   │   │   ├── AiEnvironmentPostProcessor.java # Isolates active AI provider & guards empty keys
    │   │   │   ├── CacheAndAsyncConfig.java       # Caffeine, aiTaskExecutor + MDC, Resilience4j Retry & CB
    │   │   │   ├── CorsConfig.java                # CORS mappings
    │   │   │   ├── OpenApiConfig.java             # Swagger metadata + bearerAuth JWT scheme
    │   │   │   ├── RateLimitFilter.java           # Per-IP Bucket4j filter
    │   │   │   └── RequestIdFilter.java           # X-Request-Id + SLF4J MDC correlation filter
    │   │   ├── security/
    │   │   │   ├── AppUserDetailsService.java     # Loads AppUser by username or email
    │   │   │   ├── JwtAuthenticationFilter.java   # Parses & validates Bearer JWT
    │   │   │   ├── JwtService.java                # JJWT 0.13.0 signing & verification
    │   │   │   └── SecurityConfig.java            # Stateless SecurityFilterChain + JSON 401/403
│   │   │   ├── controller/
│   │   │   │   ├── AuthController.java            # /api/auth/{register, login, logout, me}
│   │   │   │   ├── AuditController.java           # /api/audit (owner-scoped audit trail)
│   │   │   │   ├── ShortUrlController.java        # /api/urls (create, paged list, details, delete)
│   │   │   │   ├── RedirectController.java        # Public GET /{shortCode} -> 302
│   │   │   │   ├── AiController.java              # /api/ai/{status, analyze, ask, chat}
│   │   │   │   └── SystemInfoController.java      # Public /api/system/info runtime configuration
│   │   │   ├── dto/                               # Java 27 record DTOs
│   │   │   ├── exception/                         # Domain exceptions + GlobalExceptionHandler
│   │   │   ├── model/
│   │   │   │   ├── AppUser.java                   # JPA entity mapped to users
│   │   │   │   ├── AuditLog.java                  # JPA entity mapped to audit_logs
│   │   │   │   ├── RevokedToken.java              # JPA entity mapped to revoked_tokens (jti denylist)
│   │   │   │   └── ShortUrl.java                  # JPA entity mapped to short_urls (with owner)
│   │   │   ├── repository/
│   │   │   │   ├── AppUserRepository.java         # User lookups
│   │   │   │   ├── AuditLogRepository.java        # Owner-scoped audit queries
│   │   │   │   ├── RevokedTokenRepository.java    # Revoked JWT lookups & cleanup
│   │   │   │   └── ShortUrlRepository.java        # Owner-scoped queries, atomic clicks, expiry lookup
    │   │   └── service/
    │   │       ├── AiIndexingListener.java        # @Async @TransactionalEventListener(AFTER_COMMIT)
    │   │       ├── AiLinkService.java             # RAG, AI analyze, SessionMemoryAdvisor chat, Resilience4j
    │   │       ├── AuditService.java              # Structured AUDIT logger + DB audit_logs persistence
    │   │       ├── AuthService.java               # Registration, login, JWT response builder
    │   │       ├── CurrentUserService.java        # Resolves authenticated AppUser
    │   │       ├── ExpiredLinkCleanupJob.java     # @Scheduled expired link + vector purge
    │   │       ├── LinkAssistantTools.java        # Owner-scoped @Tool callbacks
    │   │       ├── RedirectCacheService.java      # @Cacheable / @CacheEvict boundary
    │   │       ├── ShortCodeGenerator.java        # SecureRandom Base62 generator + reserved words
    │   │       ├── ShortUrlCreatedEvent.java      # Post-commit event record
    │   │       ├── ShortUrlMapper.java            # Entity-to-DTO mapper
    │   │       ├── ShortUrlService.java           # Core URL lifecycle + ownership checks
    │   │       ├── UrlValidator.java              # http/https check + DNS SSRF guard
    │   │       └── WebPageScraperService.java     # Jsoup HTML extractor
    │   └── resources/
    │       ├── application.yml                    # App, DB, Flyway, AI, Security, Forwarded Headers, Graceful Shutdown
    │       ├── logback-spring.xml                 # Console/file MDC [requestId] + AUDIT file logger (backend/logs/)
    │       ├── META-INF/spring.factories          # Registers AiEnvironmentPostProcessor
    │       └── db/migration/
    │           ├── V1__create_short_urls.sql      # Initial short_urls table & indexes
    │           ├── V2__add_users_and_owner.sql    # users table + short_urls.owner_id FK & index
    │           ├── V3__add_audit_logs.sql         # audit_logs table & indexes
    │           └── V4__add_revoked_tokens_and_expiry_index.sql # revoked_tokens + expires_at index
    └── test/
        ├── java/com/urlshorter/
        │   ├── UrlShorterBackendApplicationTests.java
        │   ├── UrlShortenerIntegrationTest.java
        │   ├── config/RateLimitFilterTest.java
        │   └── service/
        │       ├── AiLinkServiceTest.java
        │       ├── AuditServiceTest.java
        │       ├── LinkAssistantToolsTest.java
        │       └── UrlValidatorTest.java
        └── resources/application.properties       # H2 test config
```

---

## Prerequisites

1. **Java 27 JDK** (e.g., `C:\Program Files\Java\jdk-27`).
2. **PostgreSQL 17** running locally on port `5432`.
3. **`pgvector` extension** installed in PostgreSQL 17 (`lib/vector.dll` and `share/extension/vector.control` + SQL files).
4. **AI API Key** (e.g., Gemini API key from Google AI Studio) — optional for core URL shortening, required for `/api/ai/{analyze,ask,chat}`.

---

## Step-by-Step Local Setup

### 1. Create Database & Enable `pgvector`

```sql
CREATE DATABASE urlshorter;
\c urlshorter
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
```

### 2. Configure `.env`

In the repository root (`.env`):

```dotenv
AI_PROVIDER=google-genai
AI_EMBEDDING_PROVIDER=google-genai
AI_API_KEY=your-gemini-api-key-here
AI_CHAT_MODEL=gemini-2.5-flash
AI_EMBEDDING_MODEL=text-embedding-004
AI_EMBEDDING_DIMENSIONS=768

POSTGRES_HOST=localhost
POSTGRES_PORT=5432
POSTGRES_DB=urlshorter
POSTGRES_USER=postgres
POSTGRES_PASSWORD=your-local-postgres-password
JWT_SECRET=urlshorter-local-dev-jwt-signing-secret-key-2026-change-in-prod
```

### 3. Run the Backend (`http://localhost:8080`)

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-27"
.\mvnw.cmd spring-boot:run
```

### 4. Verify Running Endpoints

- **Swagger UI:** `http://localhost:8080/swagger-ui.html` (use **Authorize** to test JWT-protected routes)
- **OpenAPI Spec:** `http://localhost:8080/v3/api-docs`
- **Actuator Health & Metrics:** `http://localhost:8080/actuator/health` and `http://localhost:8080/actuator/prometheus`
- **AI Status:** `http://localhost:8080/api/ai/status`

---

## Switching AI Providers via `.env` (No Code Changes)

- **Gemini:** `AI_PROVIDER=google-genai`, `AI_EMBEDDING_PROVIDER=google-genai`, `AI_CHAT_MODEL=gemini-2.5-flash`, `AI_EMBEDDING_MODEL=text-embedding-004`
- **OpenAI:** `AI_PROVIDER=openai`, `AI_EMBEDDING_PROVIDER=openai`, `AI_CHAT_MODEL=gpt-4o-mini`, `AI_EMBEDDING_MODEL=text-embedding-3-small`, `OPENAI_BASE_URL=https://api.openai.com`
- **Groq / OpenRouter + Ollama Embeddings:** `AI_PROVIDER=openai`, `AI_EMBEDDING_PROVIDER=ollama`, `OPENAI_BASE_URL=https://api.groq.com/openai`, `OLLAMA_BASE_URL=http://localhost:11434`
- **Local Ollama:** `AI_PROVIDER=ollama`, `AI_EMBEDDING_PROVIDER=ollama`, `AI_CHAT_MODEL=llama3.2`, `AI_EMBEDDING_MODEL=nomic-embed-text`

---

## Configuration Reference (`application.yml`)

| Property / Env | Default | Purpose |
|---|---|---|
| `server.port` / `server.shutdown` | `8080` / `graceful` | HTTP port & graceful drain (`20s`) |
| `spring.flyway.enabled` | `true` | Runs `V1` & `V2` SQL migrations (`baseline-on-migrate: true`) |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Verifies entities match PostgreSQL schema |
| `app.security.jwt-secret` / `jwt-expiration-ms` | dev 64-char / `86400000` | HS256 JWT signing secret & 24h TTL |
| `spring.ai.session.time-to-live` | `30d` | Spring AI JDBC session retention |
| `app.cleanup.expired-cron` | `"0 */30 * * * *"` | Cron schedule for `ExpiredLinkCleanupJob` |
| `app.ai.async-indexing` | `true` | Background `@Async` scraping & embedding post-commit |
| `app.ai.rag.similarity-threshold` | `0.35` | Minimum cosine similarity for RAG results |
| `app.rate-limit.*` | `ai=20`, `shorten=40`, `redirect=240` | Bucket4j requests/minute per IP |

---

## REST API Endpoints & Error Codes

| Method | Path | Auth | Success Code |
|---|---|---|---|
| `POST` | `/api/auth/register` | Public | `201 Created` |
| `POST` | `/api/auth/login` | Public | `200 OK` |
| `POST` | `/api/auth/logout` | JWT | `204 No Content` |
| `GET` | `/api/auth/me` | JWT | `200 OK` |
| `GET` | `/api/system/info` | Public | `200 OK` |
| `POST` | `/api/urls` | JWT | `201 Created` |
| `GET` | `/api/urls?page=0&size=10&query=` | JWT | `200 OK` |
| `GET` | `/api/urls/{shortCode}` | JWT (Owner) | `200 OK` |
| `PATCH` | `/api/urls/{shortCode}` | JWT (Owner) | `200 OK` |
| `DELETE` | `/api/urls/{shortCode}` | JWT (Owner) | `204 No Content` |
| `GET` | `/api/audit?page=0&size=20&eventType=` | JWT | `200 OK` |
| `GET` | `/{shortCode}` | Public | `302 Found` |
| `GET` | `/api/ai/status` | Public | `200 OK` |
| `POST` | `/api/ai/analyze` | JWT | `200 OK` |
| `POST` | `/api/ai/ask` | JWT | `200 OK` |
| `POST` | `/api/ai/chat` | JWT | `200 OK` |
| `GET` | `/actuator/health` | Public | `200 OK` |
| `GET` | `/actuator/prometheus` | Public | `200 OK` |

Error status codes (`{ message, timestamp }`): `400`, `401`, `403`, `404`, `409`, `410` (expired), `429` (`Retry-After`), `500`, `503` (AI missing/circuit open).

---

## Quick End-to-End Test Commands

```bash
# 1. Register and capture JWT
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","email":"alice@example.com","password":"Password123!"}' \
  | python -c "import sys, json; print(json.load(sys.stdin)['token'])")

# 2. Shorten URL
curl -i -X POST http://localhost:8080/api/urls \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://docs.spring.io/spring-ai/reference","customSlug":"spring-ai"}'

# 3. Public 302 redirect + X-Request-Id header
curl -i http://localhost:8080/spring-ai

# 4. Owner-scoped RAG & Persistent Tool Chat
curl -s -X POST http://localhost:8080/api/ai/ask \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"question":"Which link covers Spring AI?"}'

curl -s -X POST http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"message":"Show my top clicked links","conversationId":"demo-1"}'

# 5. Delete owned link
curl -i -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/urls/spring-ai
```

---

## Database, Flyway, Sessions & `pgvector` Schema

- **`users` & `short_urls`:** Managed by Flyway (`V1__create_short_urls.sql`, `V2__add_users_and_owner.sql`) with `ddl-auto: validate`.
- **`AI_SESSION` & `AI_SESSION_EVENT`:** Managed by `spring-ai-starter-model-session-jdbc` (`initialize-schema: always`, 30d TTL).
- **`vector_store`:** Managed by `PgVectorStore` (`HNSW`, `COSINE_DISTANCE`, `vector(768)`), storing `ownerId` metadata for multi-tenant RAG isolation.

---

## Security, Resilience, Tracing & Fault Tolerance

- **JWT & Ownership:** HS256 JWT + `BCrypt`; `403 Forbidden` on cross-user link reads/deletes; RAG/tool queries strictly scoped to `ownerId`.
- **SSRF Guard:** `UrlValidator.isPublicFetchTarget` blocks localhost, loopback, site-local, link-local, and multicast IPs.
- **Resilience4j:** `aiRetry` (3 attempts) + `aiCircuitBreaker` protect outbound LLM calls (`503` when open).
- **Rate Limiting & Tracing:** `RateLimitFilter` enforces Bucket4j limits (`429`); `RequestIdFilter` propagates `X-Request-Id` across HTTP and `@Async` `MDC` logs.

---

## Testing, Coverage & Checkstyle (`mvnw verify`)

Tests run offline on **H2** (`RateLimitFilterTest`, `AuditServiceTest`, `UrlValidatorTest`, `LinkAssistantToolsTest`, `AiLinkServiceTest`, `UrlShortenerIntegrationTest`, `UrlShorterBackendApplicationTests` — `15` tests total):

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-27"
.\mvnw.cmd verify
```

- **JaCoCo report:** `backend/target/site/jacoco/index.html`
- **Checkstyle check:** Validated automatically during `verify` via [`checkstyle.xml`](checkstyle.xml)
- **Package JAR:** `.\mvnw.cmd clean package`

---

## Troubleshooting

| Problem | Cause | Fix |
|---|---|---|
| `mvnw.cmd` fails with wrong Java | `JAVA_HOME` points to JDK 21 | Run `$env:JAVA_HOME = "C:\Program Files\Java\jdk-27"` |
| `401 Unauthorized` | Missing/expired JWT | Login/register via `/api/auth/*` and pass `Authorization: Bearer <token>` |
| `403 Forbidden` | Link belongs to another user | Access only your own created links |
| `extension "vector" is not available` | `pgvector` missing in Postgres 17 | Install Windows `vector.dll` + run `CREATE EXTENSION vector;` |
| `503 Service Unavailable` on `/api/ai/*` | `AI_API_KEY` blank or circuit open | Set `AI_API_KEY` in `.env` or wait `30s` cooldown |
| `429 Too Many Requests` | Bucket4j limit reached | Wait `Retry-After` seconds |
| `410 Gone` on `/{shortCode}` | Link expired | Create a fresh link |

---

## Detailed Engineering Docs (`docs/`)

Full deep-dive documentation lives in [`docs/README.md`](docs/README.md):
- [01-architecture.md](docs/01-architecture.md) · [02-api-specification.md](docs/02-api-specification.md) · [03-database-and-pgvector.md](docs/03-database-and-pgvector.md) · [04-ai-rag-and-prompts.md](docs/04-ai-rag-and-prompts.md) · [05-configuration-and-env.md](docs/05-configuration-and-env.md) · [06-security-and-reliability.md](docs/06-security-and-reliability.md) · [07-testing-and-quality.md](docs/07-testing-and-quality.md) · [08-local-setup-and-runbook.md](docs/08-local-setup-and-runbook.md) · [09-adr-decisions.md](docs/09-adr-decisions.md) · [10-observability-and-metrics.md](docs/10-observability-and-metrics.md) · [11-deployment-and-cicd.md](docs/11-deployment-and-cicd.md) · [12-ai-limitations-and-risks.md](docs/12-ai-limitations-and-risks.md) · [13-api-examples.md](docs/13-api-examples.md) · [CHANGELOG.md](docs/CHANGELOG.md)
