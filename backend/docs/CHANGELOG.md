# Backend Changelog

Notable backend milestones for `url-shorter-backend`.

## [0.5.0] — Observability, Centralized Logging & Deployment Suite

### Added
- **Prometheus & Resilience4j Metrics:** Added `micrometer-registry-prometheus` + `/actuator/prometheus` (permitted in `SecurityConfig`), `resilience4j-micrometer` (`TaggedCircuitBreakerMetrics`, `TaggedRetryMetrics`), and Caffeine `.recordStats()` in `CacheAndAsyncConfig`.
- **Reverse-Proxy Awareness:** Enabled `server.forward-headers-strategy: framework` in `application.yml` for Nginx and Kubernetes Ingress forwarded headers.
- **Structured File & Service Logging:** Added `logback-spring.xml` (MDC `[requestId]` console format + `!test` gzipped rolling file under `backend/logs/`) and SLF4J audit/diagnostic logging across `AuthService`, `ShortUrlService`, `RateLimitFilter`, `JwtAuthenticationFilter`, `LinkAssistantTools`, and `AiLinkService`.
- **DevOps Deployment Suite (`backend/deployment/` & `.github/workflows/`):** Added Dockerfile (non-root `/app/logs`), Compose stack (backend, pgvector with `init-db/01-init-extensions.sql`, Nginx, Prometheus, Alertmanager, Grafana with deterministic datasource UIDs, Loki, Promtail via `promtail-config.yml`), Kubernetes manifests, Helm chart (with `/actuator/health/{liveness,readiness}` probes), Jenkinsfile, GitHub Actions workflow (`.github/workflows/backend-ci-cd.yml`), Terraform, systemd unit, and [`frontend/Dockerfile`](../../frontend/Dockerfile).
- **End-to-End Frontend Integration:** Wired `GET /api/urls/{shortCode}` live details refresh inside `LinkCard`, `ShortenRequest.enrichWithAi` checkbox in the shortener form, `RagAskRequest.topK` selector in `RagSearchPanel`, backend-driven `GET /api/audit?eventType=` filtering (`PagedAuditResponse.availableEventTypes` using `idx_audit_logs_event_created`), Vite `/actuator` & `/swagger-ui` proxies, and removed unused `fetchAiStatus()`.
- **Server-Side JWT Logout, Friendly Exceptions & Full-Page Landing UI:** Added `POST /api/auth/logout` with `jti` revocation (`V4__add_revoked_tokens_and_expiry_index.sql`, `RevokedToken`, `TokenRevocationService`), expanded user-friendly `GlobalExceptionHandler` (`405`, `415`, missing params, data integrity `409`), public `GET /api/system/info` metadata API, and rebuilt the React frontend into an animated dark-gradient full-page landing & interactive workspace (header, hero with bespoke visual, auth + shortener + AI + audit trail driven live from backend state).
- **Audit Trail & Dedicated Audit Logging (`V3__add_audit_logs.sql`, `AuditService`, `AuditController`):** Added `audit_logs` PostgreSQL table (`AuditLog`, `AuditLogRepository`), `REQUIRES_NEW` `AuditService` recording auth (`AUTH_REGISTER`, `AUTH_LOGIN`, `AUTH_LOGOUT`, `401`/`403`), `429` rate limits, link create/delete/ownership-denied/purge, and AI actions; dedicated `AUDIT` logger writing `!test` rolling `audit.log` + `HTTP_ACCESS` latency traces in `RequestIdFilter`; `urlshorter_audit_events_total` Prometheus counter; `GET /api/audit`; and `AuditServiceTest` (`15` backend tests total).
- **Security Hardening, Business Metrics & Expanded Coverage:** Added redirect-hop SSRF validation in `WebPageScraperService`, `Cache-Control: no-store` on `302` redirects, HTTP security headers in `SecurityConfig`, expanded `RESERVED_CODES` in `ShortCodeGenerator`, default `JWT_SECRET` warning in `JwtService`, custom domain `MeterRegistry` counters (`urlshorter.*`), `UrlValidatorTest`, and `LinkAssistantToolsTest`.

---

## [0.4.0] — Enterprise Security, Resilience, Persistent Sessions & Quality Gates

### Added
- **JWT Authentication & Multi-User Ownership:** Added `spring-boot-starter-security` + `jjwt` (`0.13.0`), `AppUser` + `AppUserRepository`, `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig`, `AuthService`, `CurrentUserService`, `AuthController` (`/api/auth/{register,login,me}`), and Flyway `V2__add_users_and_owner.sql`.
- **Owner-Scoped RAG & Tools:** Added `ownerId` metadata filtering in `pgvector` and SQL queries, plus user-scoped `LinkAssistantTools` and `403 Forbidden` enforcement on cross-user link access.
- **Persistent Spring AI Session Memory:** Migrated from deprecated `ChatMemory`/`MessageChatMemoryAdvisor` to Spring AI `2.1.0` `SessionService` + `SessionMemoryAdvisor` backed by PostgreSQL (`spring-ai-starter-model-session-jdbc`), removing all compiler deprecation warnings.
- **Resilience4j Protection:** Added `aiRetry` (`Retry`) and `aiCircuitBreaker` (`CircuitBreaker`) wrapping outbound LLM calls (`503` on open circuit).
- **Tracing & Graceful Shutdown:** Added `RequestIdFilter` (`X-Request-Id` + `MDC`), async `MDC` propagation in `CacheAndAsyncConfig`, and `server.shutdown: graceful` (`20s`).
- **Scheduled Cleanup:** Added `ExpiredLinkCleanupJob` (`@Scheduled` cron) purging expired links, cache entries, and `pgvector` chunks.
- **Quality Gates:** Added `jacoco-maven-plugin` (`0.8.16`) coverage reporting and `maven-checkstyle-plugin` (`3.6.0` / `checkstyle` `14.4.0`) validation in `mvnw verify`.

---

## [0.3.0] — Production Hardening & Lifecycle Upgrades

### Added
- Actuator, SpringDoc OpenAPI (`3.2.1`), Flyway (`V1__create_short_urls.sql`), Bucket4j (`8.23.0`) rate limiting, Caffeine redirect caching, atomic click increments, post-commit `@Async` indexing, CRUD pagination/delete/expiration, and `backend/docs/` + `backend/README.md`.

---

## [0.2.0] — GenAI & `pgvector` RAG Upgrade

### Added
- Spring AI `2.1.0` (`google-genai`, `openai`, `ollama`, `pgvector`), `.env` multi-provider switching, `AiEnvironmentPostProcessor`, Jsoup SSRF-guarded scraper, RAG Q&A, Structured Output preview, and `@Tool` calling.

---

## [0.1.0] — Core URL Shortener

### Added
- Initialized Java 27 + Spring Boot `4.2.0` URL shortener (`ShortUrl`, Base62 codes, `302` redirects, integration tests).
