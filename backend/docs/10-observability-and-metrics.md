# 10 — Observability, Logging, Tracing & Metrics

## 1. Request Correlation (`RequestIdFilter` + MDC)

`RequestIdFilter` (`@Order(Ordered.HIGHEST_PRECEDENCE)`) reads `X-Request-Id` from incoming requests (or generates a 12-char ID), binds it to SLF4J `MDC` (`requestId`), and echoes `X-Request-Id` on every HTTP response.

`CacheAndAsyncConfig` attaches an `MDC` `TaskDecorator` to `aiTaskExecutor`, so background `@Async` indexing logs carry the originating HTTP `requestId`.

In `application.yml`, `server.forward-headers-strategy: framework` ensures client IP / protocol / host headers (`X-Forwarded-For`, `X-Forwarded-Proto`) forwarded by Nginx and Kubernetes Ingress are honored by rate limiting and URL generation.

---

## 2. Logback Rolling File & Console Logging (`logback-spring.xml`)

Configured in [`logback-spring.xml`](../src/main/resources/logback-spring.xml):

- **Console Pattern (`CONSOLE`):** `%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level [%X{requestId:-system}] %logger{36} - %msg%n`
- **Rolling App Log (`ROLLING_FILE`, disabled under `test` profile via top-level `<springProfile name="!test">`):**
  - Path: `${LOG_PATH:-logs}/url-shorter-backend.log` (`/app/logs/url-shorter-backend.log` inside Docker; `backend/logs/` is ignored in `.gitignore`)
  - Rotation: `SizeAndTimeBasedRollingPolicy`, max `10MB` per file, `14` days history, `200MB` total cap (`url-shorter-backend.%d{yyyy-MM-dd}.%i.log.gz`).
- **Dedicated Security & Action Audit Log (`AUDIT` logger -> `AUDIT_CONSOLE` + `!test` `AUDIT_FILE`):**
  - Path: `${LOG_PATH:-logs}/audit.log` (`30` days history, `10MB` max file size, `200MB` cap, `audit.%d{yyyy-MM-dd}.%i.log.gz`).
  - Records both per-request HTTP completion timing (`HTTP_ACCESS method=... path=... status=... durationMs=... ip=...` from `RequestIdFilter`) and persisted `AuditService` security/lifecycle events.
- **Database Audit Trail (`audit_logs` + `GET /api/audit`):**
  - Flyway `V3__add_audit_logs.sql` + `AuditService` (`@Transactional(propagation = REQUIRES_NEW)`) persists structured events (`AUTH_REGISTER`, `AUTH_LOGIN`, `AUTH_UNAUTHORIZED`, `AUTH_FORBIDDEN`, `RATE_LIMIT_EXCEEDED`, `URL_CREATE`, `URL_DELETE`, `URL_ACCESS_DENIED`, `URL_EXPIRED_PURGE`, `AI_ANALYZE`, `AI_RAG_ASK`, `AI_CHAT`) alongside `urlshorter_audit_events_total` Prometheus metrics and exposes owner-scoped history at `GET /api/audit`.
- **Docker / Loki Pipeline:** In `backend/deployment/docker/docker-compose.yml`, **Promtail** (`grafana/promtail:3.4.2`) scrapes `urlshorter-*` container logs using [`promtail-config.yml`](../deployment/monitoring/loki/promtail-config.yml), extracts `level` and `requestId` labels, and pushes them to **Loki** for querying in **Grafana**.

---

## 3. Spring Boot Actuator, Prometheus & Business Metrics

- `GET /actuator/health` (public, `show-details: always` in dev) — DB & disk health.
- `GET /actuator/health/liveness` & `GET /actuator/health/readiness` (public, enabled via `management.endpoint.health.probes.enabled: true`) — dedicated Kubernetes probe states.
- `GET /actuator/info` (public) — app info.
- `GET /actuator/prometheus` (public for Prometheus scraping; powered by `io.micrometer:micrometer-registry-prometheus`) — exports JVM, HTTP (`http_server_requests_*`), HikariCP, Caffeine cache (`cache_*` via `.recordStats()`), Resilience4j (`resilience4j_circuitbreaker_*`, `resilience4j_retry_*` via `TaggedCircuitBreakerMetrics` & `TaggedRetryMetrics` in `CacheAndAsyncConfig`), and custom domain business counters:
  - `urlshorter_links_shortened_total` (`ShortUrlService.createShortUrl`)
  - `urlshorter_redirects_total{outcome="hit|expired|not_found"}` (`ShortUrlService.resolveOriginalUrl`)
  - `urlshorter_links_expired_purged_total` (`ShortUrlService.purgeExpiredLinks`)
  - `urlshorter_ai_enrichments_total{outcome="success|skipped"}` (`AiLinkService.enrichAndIndex`)
- `GET /actuator/metrics` (JWT authenticated) — Micrometer JSON meter endpoint.
- Grafana dashboard (`url-shorter-observability.json`) visualizes all 10 panels including business link creation/redirect rates and AI enrichment outcomes.

---

## 4. Application, Security, Rate-Limit, Link & AI Log Events

| Component | Level | Event / Signal |
|---|---|---|
| `AuthService.register` | `WARN` | `Registration rejected: duplicate username={username}` / `duplicate email={email}` |
| `AuthService.register` | `INFO` | `Registered user id={id} username={username}` |
| `AuthService.login` | `INFO` | `User signed in id={id} username={username}` |
| `JwtAuthenticationFilter` | `DEBUG` | `Rejected JWT authentication for path={uri}: {reason}` |
| `RateLimitFilter` | `WARN` | `Rate limit exceeded tier={tier} ip={ip} method={method} path={path} retryAfter={sec}s` |
| `ShortUrlService.createShortUrl` | `INFO` | `Created short URL shortCode={code} ownerId={id} asyncEnrich={bool} expiresAt={ts}` |
| `ShortUrlService.resolveTargetUrl` | `WARN` / `DEBUG` | `Expired redirect attempted shortCode={code}` / `Resolved redirect shortCode={code}` |
| `ShortUrlService.deleteShortUrl` | `INFO` | `Deleted short URL shortCode={code} ownerId={id}` |
| `ShortUrlService.assertOwnership` | `WARN` | `Access denied shortCode={code} requesterId={id}` |
| `WebPageScraperService.scrape` | `DEBUG` | `Could not scrape {url}: {reason}` |
| `LinkAssistantTools` | `INFO` | `AI tool invoked: {shortenUrl\|searchSavedLinks\|getTopClickedLinks\|getLinkDetails} ownerId={id} ...` |
| `AiLinkService.enrichAndIndex` | `INFO` / `WARN` | `Enriched shortCode={code} category={cat} safetyStatus={status} ragIndexed={bool}` / `AI enrichment skipped for {code}: {reason}` |
| `AiLinkService` RAG / Vector | `WARN` | `Vector search failed...` / `Vector indexing failed...` / `Failed to remove vector entries...` |
| `AiLinkService.logUsage` | `INFO` | `AI [rag-ask\|tool-chat] tokens -> prompt={n}, completion={n}, total={n}` |
| `ExpiredLinkCleanupJob` | `INFO` | `Expired link cleanup job removed {N} expired short URL(s).` |
| `GlobalExceptionHandler.handleUnexpected` | `ERROR` | `Unhandled server error` with server-side stack trace |

---

## 5. Test Coverage Reporting (`JaCoCo`)

`jacoco-maven-plugin` (`0.8.16`) automatically generates HTML/XML coverage reports on `mvnw test` / `mvnw verify` at:

- `backend/target/site/jacoco/index.html`
