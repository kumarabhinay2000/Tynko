# 02 — REST API Specification

- **Base URL (Local):** `http://localhost:8080`
- **Interactive Swagger UI:** `http://localhost:8080/swagger-ui.html` (supports JWT via **Authorize** `bearerAuth` button)
- **OpenAPI Spec:** `http://localhost:8080/v3/api-docs`
- **Actuator:** `GET /actuator/health`, `GET /actuator/health/liveness`, `GET /actuator/health/readiness`, `GET /actuator/info`, `GET /actuator/prometheus` (public); `GET /actuator/metrics` (authenticated)
- **Tracing & Security Headers:** Every response includes `X-Request-Id` alongside `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, and `Permissions-Policy`.

---

## Endpoints Summary

| Method | Path | Auth | Description | Success Status |
|---|---|---|---|---|
| `POST` | `/api/auth/register` | Public | Register user account (`users`) & return JWT | `201 Created` |
| `POST` | `/api/auth/login` | Public | Authenticate by username/email & return JWT | `200 OK` |
| `POST` | `/api/auth/logout` | JWT | Revoke current JWT `jti` on server & audit logout | `204 No Content` |
| `GET` | `/api/auth/me` | JWT | Return current authenticated user profile | `200 OK` |
| `GET` | `/api/system/info` | Public | Runtime validation limits, rate limits & AI provider status | `200 OK` |
| `POST` | `/api/urls` | JWT | Create short URL owned by authenticated user | `201 Created` |
| `GET` | `/api/urls` | JWT | Paginated links owned by current user (`?page=0&size=10`) | `200 OK` |
| `GET` | `/api/urls/{shortCode}` | JWT (Owner) | Inspect owned link metadata and click stats | `200 OK` |
| `DELETE` | `/api/urls/{shortCode}` | JWT (Owner) | Delete owned link from DB, cache, and `pgvector` | `204 No Content` |
| `GET` | `/api/audit` | JWT | Paginated security & lifecycle audit trail (`?page=0&size=20&eventType=`) + `availableEventTypes` | `200 OK` |
| `GET` | `/{shortCode}` | Public | Redirect to original URL (checks expiry, increments click count) | `302 Found` |
| `GET` | `/api/ai/status` | Public | Active AI provider, model, and vector store readiness | `200 OK` |
| `POST` | `/api/ai/analyze` | JWT | AI summary, category, tags, safety check, slug ideas | `200 OK` |
| `POST` | `/api/ai/ask` | JWT | Owner-scoped semantic RAG Q&A over saved links | `200 OK` |
| `POST` | `/api/ai/chat` | JWT | Persistent multi-turn assistant (`SessionService` + `@Tool`) | `200 OK` |

---

## 1. Authentication Endpoints (`/api/auth`)

### `POST /api/auth/register`

```json
{
  "username": "alice",
  "email": "alice@example.com",
  "password": "Password123!"
}
```

Constraints: `username` `3–64` (`^[a-zA-Z0-9._-]+$`), valid `email`, `password` `8–100` chars. Returns `201 Created` (`AuthResponse`) or `409 Conflict` (`DuplicateUserException`).

### `POST /api/auth/login`

```json
{
  "usernameOrEmail": "alice@example.com",
  "password": "Password123!"
}
```

**Response (`200 OK`, `AuthResponse`):**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresInMs": 86400000,
  "user": {
    "id": 1,
    "username": "alice",
    "email": "alice@example.com",
    "role": "USER"
  }
}
```

### `GET /api/auth/me`

Requires `Authorization: Bearer <token>`. Returns `UserProfileResponse` (`200 OK`) or `401 Unauthorized`.

---

## 2. URL Shortening, CRUD & Redirection

All `/api/urls/**` endpoints require `Authorization: Bearer <token>`. Single-link `GET`, `PATCH`, and `DELETE` enforce ownership (`403 Forbidden` if owned by another user).

- `POST /api/urls` (`ShortenRequest`: `originalUrl`, optional `customSlug`, `enrichWithAi`, `expiresAt`) -> `201 Created` (`ShortUrlResponse`).
- `GET /api/urls?page=0&size=10&query=` -> `200 OK` (`PagedUrlResponse`, scoped to current user, optional case-insensitive keyword filter).
- `GET /api/urls/{shortCode}` -> `200 OK`, `403 Forbidden`, or `404 Not Found`.
- `PATCH /api/urls/{shortCode}` (`UpdateShortUrlRequest`: optional `originalUrl`, `expiresAt`, `clearExpiration`) -> `200 OK` (updates target/expiry & evicts redirect cache).
- `DELETE /api/urls/{shortCode}` -> `204 No Content`, `403 Forbidden`, or `404 Not Found`.
- `GET /{shortCode}` (public) -> `302 Found` (`Location` + `Cache-Control: no-store` so clicks and expiry are never bypassed by HTTP caching), `404 Not Found`, or `410 Gone` if expired.

---

## 3. GenAI Endpoints (`/api/ai`)

- `GET /api/ai/status` -> public `AiStatusResponse`.
- `POST /api/ai/analyze` (JWT) -> `LinkAnalysisResponse`.
- `POST /api/ai/ask` (JWT) -> `RagAskResponse` (retrieves and cites **only** the caller's saved links).
- `POST /api/ai/chat` (JWT) -> accepts `{ "message": "...", "conversationId": "optional-session-id" }` and stores conversation history under `<userId>:<conversationId>` in PostgreSQL `SessionService`.

---

## Standard Error Format & Status Codes

```json
{
  "message": "Authentication required. Please sign in.",
  "timestamp": "2026-11-29T00:15:00Z"
}
```

| Cause | HTTP Status |
|---|---|
| `InvalidUrlException`, validation error, malformed JSON/params | `400 Bad Request` |
| Missing/invalid JWT or bad login credentials | `401 Unauthorized` |
| Accessing or deleting another user's link (`AccessDeniedException`) | `403 Forbidden` |
| `ShortUrlNotFoundException`, `NoResourceFoundException` | `404 Not Found` |
| `HttpRequestMethodNotSupportedException` | `405 Method Not Allowed` |
| `DuplicateSlugException`, `DuplicateUserException`, `DataIntegrityViolationException` | `409 Conflict` |
| `ShortUrlExpiredException` | `410 Gone` |
| `HttpMediaTypeNotSupportedException` | `415 Unsupported Media Type` |
| Bucket4j rate limit exceeded (`RateLimitFilter`) | `429 Too Many Requests` (`Retry-After` header) |
| Unhandled server error | `500 Internal Server Error` |
| `AiUnavailableException` or Resilience4j `CallNotPermittedException` | `503 Service Unavailable` |
