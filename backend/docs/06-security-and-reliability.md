# 06 — Security, Rate Limiting & Reliability

## 1. Stateless Authentication & Multi-User Ownership

- **JWT Authentication & Server-Side Logout (`SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `TokenRevocationService`):**
  - Uses HS256 signed JWTs (`JJWT 0.13.0`) with unique `jti` claims and `BCryptPasswordEncoder` password hashes stored in `users`.
  - `POST /api/auth/logout` revokes the active JWT's `jti` in `TokenRevocationService` (Caffeine cache + `revoked_tokens` table via `V4`) and `ExpiredLinkCleanupJob` purges expired revocations.
  - `JwtService` logs a startup `WARN` if the default development `JWT_SECRET` placeholder is still active.
  - HTTP Security Headers: `SecurityConfig` sets `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, and `Permissions-Policy: camera=(), microphone=(), geolocation=()`.
  - Protected endpoints (`/api/urls/**`, `/api/audit/**`, `/api/ai/{analyze,ask,chat}`, `/api/auth/{me,logout}`, `/actuator/metrics/**`) require `Authorization: Bearer <token>`.
  - Public endpoints: `GET /{shortCode}` (`Cache-Control: no-store`), `/api/auth/{register,login}`, `GET /api/ai/status`, `GET /api/system/info`, `/actuator/health/**`, `/actuator/{info,prometheus}`, `/swagger-ui/**`, `/v3/api-docs/**` (Swagger UI & `/actuator/{metrics,prometheus}` are blocked at the public Nginx edge).
- **Ownership Isolation:**
  - `ShortUrlService.getUrlDetails`, `updateShortUrl`, and `deleteShortUrl` reject cross-user access with `403 Forbidden`.
  - `AiLinkService.findRelevantLinks` filters `pgvector` and SQL fallback queries by `ownerId`, and chat sessions are scoped to `ownerId:conversationId`.

## 2. Input, Slug & Expiration Validation

- **URL Validation (`UrlValidator`):** Allows only `http://` / `https://` with valid host, max `2048` characters.
- **Custom Slugs (`ShortUrlService` & `ShortCodeGenerator`):** Matches `^[a-zA-Z0-9_-]{3,32}$`, blocks reserved paths (`api`, `error`, `health`, `actuator`, `swagger-ui`, `login`, `register`, `logout`, `metrics`, `prometheus`, `favicon`, `robots`, `sitemap`, `admin`, `status`), and returns `409 Conflict` on duplicates.
- **Expiration:** Optional `expiresAt` must be in the future (`400`); expired redirects return `410 Gone` and are purged by `ExpiredLinkCleanupJob`.

## 3. SSRF Protection (`UrlValidator.isPublicFetchTarget`)

DNS resolution rejects `localhost`, loopback (`127.0.0.0/8`, `::1`), site-local (`10.x`, `172.16-31.x`, `192.168.x`), link-local (`169.254.0.0/16`), any-local, and multicast IPs before connecting (`5s` timeout, `512 KB` limit). `WebPageScraperService` also disables automatic HTTP redirect following and re-validates every `Location` hop (max `3` redirects) to prevent redirect-based SSRF bypasses.

## 4. Rate Limiting, Tracing, Resilience & Graceful Shutdown

- **Bucket4j Rate Limiting (`RateLimitFilter`):** Per-IP limits (`20/min` AI, `40/min` shorten, `240/min` redirect) returning `429 Too Many Requests` + `Retry-After`. Keys off `request.getRemoteAddr()` resolved via `server.forward-headers-strategy: framework` (Nginx overwrites `X-Forwarded-For` with `$remote_addr` to prevent header spoofing).
- **Resilience4j:** `Retry` + `CircuitBreaker` guard outbound LLM calls and return `503 Service Unavailable` when open.
- **Request Correlation & Audit Trail (`RequestIdFilter` + `AuditService` + `AUDIT` Logger):** Propagates `X-Request-Id` via `MDC` across HTTP and `@Async` threads, emits `HTTP_ACCESS` latency audit lines, and persists security/lifecycle events (`AUTH_*`, `RATE_LIMIT_EXCEEDED`, `URL_*`, `AI_*`) to `audit_logs` (`V3__add_audit_logs.sql`) + rolling `logs/audit.log` (`!test` profile).
- **Graceful Shutdown:** `server.shutdown: graceful` waits up to `20s` for in-flight requests to finish cleanly.
- **Exception Hygiene (`GlobalExceptionHandler`):** Maps `400`, `401`, `403`, `404`, `405`, `409`, `410`, `415`, `500`, and `503` into user-friendly `ErrorResponse` JSON without leaking stack traces or technical exception names.
