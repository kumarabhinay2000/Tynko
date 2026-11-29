# 04 — API Integration & Contracts (`src/api/urlApi.ts`, `src/types/url.ts`)

## 1. Base Paths & Proxy Mapping

All requests use **relative API paths** so there are no hardcoded backend hostnames in compiled frontend assets:

- `AUTH_API_BASE`: `/api/auth`
- `URL_API_BASE`: `/api/urls`
- `AI_API_BASE`: `/api/ai`
- `AUDIT_API_BASE`: `/api/audit`
- `SYSTEM_API_BASE`: `/api/system`

In local development ([`vite.config.ts`](../vite.config.ts)), Vite forwards `/api`, `/actuator`, `/swagger-ui`, and `/v3` to `http://localhost:8080`. In production Docker/Kubernetes deployments, Nginx handles routing (see [`11-deployment-and-cicd.md`](11-deployment-and-cicd.md)).

---

## 2. Backend Endpoint Integration Matrix

| Function (`urlApi.ts`) | Method & Path | Auth Header | TypeScript Response Type (`url.ts`) |
|---|---|---|---|
| `fetchSystemInfo()` | `GET /api/system/info` | Public | `SystemInfoResponse` |
| `registerUser(...)` | `POST /api/auth/register` | Public | `AuthResponse` |
| `loginUser(...)` | `POST /api/auth/login` | Public | `AuthResponse` |
| `logoutUser()` | `POST /api/auth/logout` | Bearer JWT | `204 No Content` |
| `fetchCurrentUser()` | `GET /api/auth/me` | Bearer JWT | `UserProfile` |
| `createShortUrl(...)` | `POST /api/urls` | Bearer JWT | `ShortUrlResponse` |
| `fetchRecentUrls(page, size, query)` | `GET /api/urls?page=&size=&query=` | Bearer JWT | `PagedUrlResponse` |
| `fetchShortUrlDetails(shortCode)` | `GET /api/urls/{shortCode}` | Bearer JWT | `ShortUrlResponse` |
| `updateShortUrl(shortCode, payload)` | `PATCH /api/urls/{shortCode}` | Bearer JWT | `ShortUrlResponse` |
| `deleteShortUrl(shortCode)` | `DELETE /api/urls/{shortCode}` | Bearer JWT | `void` (`204 No Content`) |
| `analyzeUrl(originalUrl)` | `POST /api/ai/analyze` | Bearer JWT | `LinkAnalysisResponse` |
| `askRag(question, topK)` | `POST /api/ai/ask` | Bearer JWT | `RagAskResponse` |
| `sendAiChat(message, conversationId)` | `POST /api/ai/chat` | Bearer JWT | `AiChatResponse` |
| `fetchAuditLogs(page, size, eventType)` | `GET /api/audit?page=&size=&eventType=` | Bearer JWT | `PagedAuditResponse` |

---

## 3. Session Token & Error Handling Flow (`apiFetch` + `extractErrorMessage`)

1. **Bearer Injection:** `authHeaders()` attaches `Authorization: Bearer <token>` from `window.localStorage` (`urlshorter_jwt`) safely wrapped in `try/catch` for privacy-restricted browsers.
2. **Automatic `401` Eviction:** If any protected request returns `401`, `apiFetch()` immediately invokes `clearStoredToken()` so stale or logged-out tokens are never reused.
3. **User-Friendly Error Mapping:** `extractErrorMessage()` parses `{ message, timestamp }` (`ApiErrorResponse`) returned by the backend's `GlobalExceptionHandler` (`400`, `401`, `403`, `404`, `405`, `409`, `410`, `415`, `429`, `500`, `503`). When non-JSON proxy/network errors occur, clean user-facing fallback messages are generated for `401`, `403`, `429`, `5xx`, and network disconnections (`"Network connection failed. Check that the backend service is running."`).
