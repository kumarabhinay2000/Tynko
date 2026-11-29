# 07 — Testing, Coverage & Code Quality

## Test Suite Overview

All tests run offline using in-memory **H2** (`spring.flyway.enabled=false`, `app.ai.async-indexing=false`) with full Spring Security filter integration and Mockito mocks.

| Test Class | Type | Tests | Coverage |
|---|---|---|---|
| `RateLimitFilterTest` | Unit (MockServlet) | 2 | Bucket4j per-IP enforcement returning `429` + `Retry-After` and rejecting spoofed `X-Forwarded-For` bypasses |
| `AuditServiceTest` | Unit (JUnit 5 + Mockito) | 2 | Audit truncation, `SimpleMeterRegistry` counters, `PagedAuditResponse` pagination, and fail-safe persistence exception handling |
| `UrlValidatorTest` | Unit (JUnit 5) | 2 | `normalizeAndValidate` scheme/host rules and `isPublicFetchTarget` SSRF IP/loopback/metadata blocks |
| `LinkAssistantToolsTest` | Unit (JUnit 5 + Mockito) | 1 | Owner-scoped `@Tool` callbacks (`shortenUrl`, `searchSavedLinks`, `getTopClickedLinks`, `getLinkDetails`) and cross-user `null` isolation |
| `AiLinkServiceTest` | Unit (JUnit 5 + Mockito) | 2 | Structured output slug sanitization; owner-scoped RAG retrieval, `SessionService` (`DefaultSessionService` + `InMemorySessionRepository`) memory, Resilience4j `Retry`/`CircuitBreaker`, `SimpleMeterRegistry`, and `VectorStore.delete` |
| `UrlShortenerIntegrationTest` | Integration (`MockMvc` + Spring Security) | 5 | Public vs `401` protected endpoints, `/api/system/info`, security headers, `/actuator/health/{liveness,readiness}`, `/actuator/prometheus` + business/audit metrics, `Cache-Control: no-store` redirects, JWT register/login (`409`, `401` audit row), `POST /api/auth/logout` token revocation, `405` friendly error, `?query=` search, `PATCH` update + cache eviction, cross-user `403`, `/api/audit` trail, reserved slug `400`, expired `410` + purge, and `/api/ai/status` + `503` |
| `UrlShorterBackendApplicationTests` | Context Smoke Test | 1 | Full Spring Boot context startup check |

**Total Backend Tests:** `15`

### Frontend Test Suite (`Vitest`)

- `src/api/urlApi.test.ts` (`3` tests) — Token lifecycle (`register` + `logout` `POST /api/auth/logout` revocation), `PATCH` `updateShortUrl`, `fetchShortUrlDetails`, filtered `fetchAuditLogs`, and friendly HTTP error handling.
- `src/App.test.tsx` (`1` test) — Renders live `/api/system/info` limits, auth controls, shortener form, and verifies zero AI dots/hyphens.

---

## Code Quality & Coverage Gates

- **JaCoCo (`0.8.16`):** Generates HTML/XML coverage reports during `test` at `backend/target/site/jacoco/index.html`.
- **Checkstyle (`maven-checkstyle-plugin` `3.6.0`, `checkstyle` `14.4.0`):** Enforces [`checkstyle.xml`](../checkstyle.xml) across both `src/main/java` and `src/test/java` during `mvnw verify` (no star imports, no unused/redundant imports, braces required, max line length `140`, no empty catch blocks).

---

## Verification Commands

### Backend Full Verify (Tests + JaCoCo + Checkstyle)

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-27"
.\mvnw.cmd verify
```

### Frontend Build, Lint & Test

```powershell
cd frontend
npm run build
npm run lint
npm test
```
