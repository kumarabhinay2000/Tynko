# 01 — Frontend Architecture & Runtime Flows

## 1. High-Level Architecture

The frontend is a **Single Page Application (SPA)** built with **React 19**, **TypeScript**, and **Vite**. It renders the public landing experience (`Header`, `Hero`, `Workspace`, `Capabilities`, `Footer`) cleanly in one responsive viewport without static demo datasets — all quotas, validation limits, AI provider state, saved links, RAG answers, tool conversations, and security audit logs come live from the Spring Boot backend.

```mermaid
flowchart TD
    Browser["Browser (:5173 dev / :80 edge)"] --> ViteOrNginx["Vite Dev Proxy / Nginx Gateway"]
    ViteOrNginx -->|"GET /, /assets/*"| App["React App (App.tsx)"]
    ViteOrNginx -->|"/api/*, /actuator/*, /swagger-ui/*"| Backend["Spring Boot Backend (:8080)"]
    App --> Boot["Bootstrap Effect: /api/system/info + /api/auth/me"]
    App --> Auth["AuthPanel (Sign In / Register / POST Logout)"]
    App --> Shortener["URL Form + LinkCard (QR PNG, Edit PATCH, Details GET, Delete)"]
    App --> Rag["RagSearchPanel (POST /api/ai/ask + topK)"]
    App --> Chat["AiChatPanel (POST /api/ai/chat + SessionService)"]
    App --> Audit["AuditPanel (GET /api/audit + eventType filter)"]
```

---

## 2. Bootstrap & Session Lifecycle

1. **Public Configuration Load:** On mount, `App.tsx` calls `GET /api/system/info` (`fetchSystemInfo()`). This hydrates rate limits (`aiRequestsPerMinute`, `shortenRequestsPerMinute`, `redirectRequestsPerMinute`), validation lengths (`maxUrlLength`, `slugMinLength`, `slugMaxLength`, `usernameMinLength`, `passwordMinLength`), service name, and `aiStatus` without hardcoding backend settings in the client bundle.
2. **JWT Session Restoration:** If `localStorage.getItem('urlshorter_jwt')` contains a token on load, `App.tsx` verifies it via `GET /api/auth/me` (`fetchCurrentUser()`). If the backend rejects (`401 Unauthorized` — e.g., expired or revoked `jti`), `apiFetch()` automatically clears local storage and returns the UI to unauthenticated landing state.
3. **Authenticated Sync & Focus Refresh:** When `user` is present, `App.tsx` loads page `0` of `GET /api/urls` (`fetchRecentUrls(0, 10, query)`), preserving active search filters on browser window focus.
4. **Server-Revoked Logout:** Clicking **Log Out** or **Sign Out Session** calls `POST /api/auth/logout` (`logoutUser()`), which revokes the token's `jti` on the backend before clearing local storage and resetting UI state.

---

## 3. Directory Structure (`frontend/src`)

```text
frontend/src/
├── main.tsx                     # StrictMode root mount into #root
├── index.css                    # CSS variables, midnight-teal gradient background, reduced motion rules
├── App.css                      # Full-page header, hero, glass cards, tabs, skeleton shimmers, tables, QR/edit drawers
├── App.tsx                      # Root landing + workspace page & state orchestration
├── api/
│   ├── urlApi.ts                # Typed fetch wrapper, Bearer injection, 401 auto-logout, friendly error messages
│   └── urlApi.test.ts           # Vitest unit tests for auth revocation, PATCH updates, details, and errors
├── App.test.tsx                 # Component integration test for live limits, auth controls, and copy hygiene
├── assets/
│   └── hero-visual.jpg          # Custom 16:9 frosted routing prism illustration aligned to theme palette
├── hooks/
│   └── useReveal.ts             # IntersectionObserver scroll-reveal hook (.is-visible)
├── types/
│   └── url.ts                   # Strict TypeScript interfaces matching backend Java DTO records
└── components/
    ├── AiChatPanel.tsx          # Multi-turn SessionService assistant & tool link cards
    ├── AuditPanel.tsx           # Owner-scoped security & lifecycle audit table with eventType filter
    ├── AuthPanel.tsx            # Sign In / Register form with backend min-length hints
    ├── CopyButton.tsx           # Clipboard API copy control with textarea fallback
    ├── LinkCard.tsx             # Link item card with Copy, Details refresh, QR PNG download, PATCH Edit, Delete
    └── RagSearchPanel.tsx       # Owner-scoped semantic search with topK limit and dynamic category chips
```
