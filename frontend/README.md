# LinkVault — AI URL Shortener Frontend

A modern **React 19 + TypeScript + Vite 8** Single Page Application (SPA) pairing an executive full-page gradient landing experience with unified **JWT Sign In / Register / Revocable Logout**, live **URL Shortening + Offline QR PNG Export + Inline Editing**, **Owner-Scoped `pgvector` RAG Search**, **JDBC `SessionService` Tool Chat**, and a filterable **Security Audit Trail**.

---

## Table of Contents

1. [Key Features](#key-features)
2. [Tech Stack & Versions](#tech-stack--versions)
3. [Architecture & Data Flow](#architecture--data-flow)
4. [Complete Folder & File Structure](#complete-folder--file-structure)
5. [Prerequisites](#prerequisites)
6. [Local Setup & Proxy Configuration](#local-setup--proxy-configuration)
7. [API Integration & Zero Hardcoding](#api-integration--zero-hardcoding)
8. [Testing, Type-Checking & Linting](#testing-type-checking--linting)
9. [Deployment & Hosting (`deployment/`)](#deployment--hosting-deployment)
10. [Troubleshooting](#troubleshooting)
11. [Engineering Docs (`docs/`)](#engineering-docs-docs)

---

## Key Features

- **Unified Full-Page Landing & Auth (`App.tsx`, `AuthPanel.tsx`):** Sticky frosted header, hero section aligned with bespoke illustration [`hero-visual.jpg`](src/assets/hero-visual.jpg), IntersectionObserver scroll reveals ([`useReveal.ts`](src/hooks/useReveal.ts)), skeleton shimmer loaders, and side-by-side Shortener + Sign In / Register / Log Out (`POST /api/auth/logout` token revocation).
- **Complete URL Lifecycle (`LinkCard.tsx`):** Shorten URLs with custom slugs, optional expiration (`1h`..`30d` or never), `enrichWithAi` checkbox, metadata preview (`POST /api/ai/analyze`), keyword search (`GET /api/urls?query=`), live server detail inspection (`GET /api/urls/{shortCode}`), inline `PATCH` editing, client-side QR PNG generation & download (`qrcode`), one-click copy, and delete.
- **GenAI Search & Session Assistant (`RagSearchPanel.tsx`, `AiChatPanel.tsx`):** Semantic retrieval over saved links with configurable `topK` (`2`, `4`, `6`, `10`) + dynamic category chips derived from user links, and persistent multi-turn `@Tool` assistant.
- **Security Audit Explorer (`AuditPanel.tsx`):** Live paginated audit trail (`GET /api/audit`) with backend-driven `availableEventTypes` dropdown (`idx_audit_logs_event_created`), outcomes, request correlation IDs, and client IPs.
- **Strict Clean-Copy & Quality Enforcement:** Enforces strict TypeScript (`tsc -b`), `Oxlint` React hook checks (`0` warnings), `Vitest` unit/component tests, and zero AI-style punctuation (`—`, `–`, `·`, `•`) in UI copy.

---

## Tech Stack & Versions

| Layer | Technology | Version / Package |
|---|---|---|
| UI Framework | React | `19.3.1` (`react`, `react-dom`) |
| Language | TypeScript | `~7.0.2` (strict `verbatimModuleSyntax`, `erasableSyntaxOnly`) |
| Build & Dev Server | Vite + React Plugin | `8.4.0` (`vite`, `@vitejs/plugin-react` `6.3.0`) |
| Client QR Code | node-qrcode | `1.5.4` (`qrcode`, `@types/qrcode` `1.5.6`) |
| Linter | Oxlint | `1.94.0` (`react`, `typescript`, `oxc` plugins) |
| Testing | Vitest + Testing Library + jsdom | `5.1.2`, `@testing-library/react` `16.3.3`, `jsdom` `31.0.1` |

---

## Architecture & Data Flow

```mermaid
flowchart LR
    Visitor["Browser (:5173 dev / :80 edge)"] --> Proxy["Vite Proxy / Nginx"]
    Proxy -->|"GET / , /assets/*"| UI["React App (App.tsx)"]
    Proxy -->|"/api/* , /actuator/* , /swagger-ui/*"| API["Spring Boot Backend (:8080)"]
    UI --> Boot["GET /api/system/info + GET /api/auth/me"]
    UI --> Auth["AuthPanel + Logout (POST /api/auth/logout)"]
    UI --> Links["Shortener Form + LinkCard (POST/GET/PATCH/DELETE + QR PNG)"]
    UI --> Search["RagSearchPanel (POST /api/ai/ask) + AiChatPanel (POST /api/ai/chat)"]
    UI --> Audit["AuditPanel (GET /api/audit?eventType=)"]
```

---

## Complete Folder & File Structure

```text
frontend/
├── index.html                           # HTML entrypoint, fonts, page title
├── package.json                         # Dependencies & npm scripts (dev, build, lint, test, preview)
├── tsconfig.json / tsconfig.app.json    # Strict TypeScript compiler configuration
├── vite.config.ts                       # Dev server (:5173) & backend proxy rules
├── vitest.config.ts                     # jsdom test environment configuration
├── .oxlintrc.json                       # Oxlint React/TypeScript static rules
├── Dockerfile / .dockerignore / nginx.conf # Standalone Compose image files
├── deployment/                          # Complete DevOps suite (Docker, Compose, Nginx, K8s, Helm, CI/CD, Hosting CDN, Monitoring, Terraform)
├── docs/                                # Detailed engineering docs (01..12 + CHANGELOG.md)
└── src/
    ├── main.tsx                         # React StrictMode mount
    ├── index.css                        # Gradient theme variables & reduced-motion CSS
    ├── App.css                          # Landing layout, glass cards, animations, audit table, QR/edit drawers
    ├── App.tsx                          # Full-page landing + interactive workspace root
    ├── App.test.tsx                     # Component test for live backend telemetry & UI copy hygiene
    ├── api/
    │   ├── urlApi.ts                    # Typed HTTP client, Bearer JWT injection, 401 eviction, friendly errors
    │   └── urlApi.test.ts               # API unit tests (logout, PATCH, details, audit filters, errors)
    ├── assets/hero-visual.jpg           # Custom frosted routing prism landing illustration
    ├── hooks/useReveal.ts               # IntersectionObserver scroll-reveal hook
    ├── types/url.ts                     # TypeScript interfaces mirroring backend DTO records
    └── components/
        ├── AuthPanel.tsx                # Sign In & Registration card
        ├── LinkCard.tsx                 # Short link card (Copy, Details GET, QR PNG download, Edit PATCH, Delete)
        ├── RagSearchPanel.tsx           # Semantic vector search with topK limit & category chips
        ├── AiChatPanel.tsx              # Multi-turn SessionService assistant
        ├── AuditPanel.tsx               # Security/lifecycle audit log table & eventType filter
        └── CopyButton.tsx               # Clipboard API copy button with fallback
```

---

## Prerequisites

1. **Node.js `22+`** and **npm `10+`**
2. **Backend Running on `http://localhost:8080`** (`cd backend && .\mvnw.cmd spring-boot:run`) for live auth, URL persistence, AI search, and audit APIs.

---

## Local Setup & Proxy Configuration

```powershell
cd frontend
npm ci
npm run dev
```

- **UI URL:** `http://localhost:5173`
- **Configured Dev Proxies (`vite.config.ts`):** `/api`, `/actuator`, `/swagger-ui`, and `/v3` forward automatically to `http://localhost:8080`.

---

## API Integration & Zero Hardcoding

Every operational limit, quota, validation rule, and status shown on the landing page is fetched live from backend endpoints:
- `GET /api/system/info` -> `maxUrlLength`, `slugMinLength`–`slugMaxLength`, `usernameMinLength`, `passwordMinLength`, `aiRequestsPerMinute`, `shortenRequestsPerMinute`, `redirectRequestsPerMinute`, `serviceName`, and `aiStatus`
- `POST /api/auth/{register,login,logout}` & `GET /api/auth/me`
- `POST /api/urls`, `GET /api/urls?page=&size=&query=`, `GET /api/urls/{shortCode}`, `PATCH /api/urls/{shortCode}`, `DELETE /api/urls/{shortCode}`
- `POST /api/ai/{analyze,ask,chat}` & `GET /api/audit?page=&size=&eventType=` (`availableEventTypes`)

---

## Testing, Type-Checking & Linting

```powershell
cd frontend
npm run build     # tsc -b + vite build -> dist/
npm run lint      # Oxlint across 15 files (116 rules)
npm test          # Vitest (urlApi.test.ts + App.test.tsx)
```

---

## Deployment & Hosting (`deployment/`)

Production artifacts live in [`deployment/README.md`](deployment/README.md):
- Hardened non-root Docker (`nginxinc/nginx-unprivileged:1.27-alpine`, `:8080`) & Compose stack
- Nginx SPA routing, CSP/security headers, 30d immutable asset caching, `stub_status` exporter
- Kubernetes (`Deployment`, `Service`, `Ingress` TLS, `HPA`, `PDB`), Helm Chart & Terraform IaC
- GitHub Actions (`frontend-ci-cd.yml`), Jenkinsfile, Vercel/Netlify/Static CDN `_headers`/`_redirects`, and Lighthouse CI budgets

---

## Troubleshooting

| Issue | Likely Cause | Resolution |
|---|---|---|
| `/api/*` or footer links fail in dev | Backend `:8080` not started | Start Spring Boot backend (`mvnw.cmd spring-boot:run`) |
| `401` redirects back to Sign In | JWT expired or revoked via `POST /api/auth/logout` | Sign in again via Auth card |
| AI tools return `503` | `AI_API_KEY` blank in `.env` or circuit breaker open | Set API key and wait `30s` cooldown |

---

## Engineering Docs (`docs/`)

Full deep-dive documentation lives in [`docs/README.md`](docs/README.md):
- [01-architecture.md](docs/01-architecture.md) | [02-design-system-and-ui.md](docs/02-design-system-and-ui.md) | [03-components-and-state.md](docs/03-components-and-state.md) | [04-api-integration-and-contracts.md](docs/04-api-integration-and-contracts.md) | [05-configuration-and-build.md](docs/05-configuration-and-build.md) | [06-security-and-accessibility.md](docs/06-security-and-accessibility.md) | [07-testing-and-quality.md](docs/07-testing-and-quality.md) | [08-local-setup-and-runbook.md](docs/08-local-setup-and-runbook.md) | [09-adr-decisions.md](docs/09-adr-decisions.md) | [10-performance-and-observability.md](docs/10-performance-and-observability.md) | [11-deployment-and-cicd.md](docs/11-deployment-and-cicd.md) | [12-limitations-and-roadmap.md](docs/12-limitations-and-roadmap.md) | [CHANGELOG.md](docs/CHANGELOG.md)
