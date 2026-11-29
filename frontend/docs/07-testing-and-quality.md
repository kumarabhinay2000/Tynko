# 07 — Testing, Linting & Quality Gates

## Verification Gates Overview

| Check | Tool | Command | Scope |
|---|---|---|---|
| Type-Check & Production Bundle | TypeScript `~7.0.2` + Vite `8.4.0` | `npm run build` (`tsc -b && vite build`) | Strict type validation across `src/` + bundle output in `dist/` |
| Static Analysis & React Hooks | Oxlint `1.94.0` | `npm run lint` | `15` source/test files across `116` rules (`react`, `typescript`, `oxc`) |
| Unit & Component Tests | Vitest `5.1.2` + `jsdom` + Testing Library | `npm test` (`vitest run`) | API client, JWT revocation, PATCH/details/audit integration, landing page render |

---

## Test Suite Breakdown

### 1. [`src/api/urlApi.test.ts`](../src/api/urlApi.test.ts) (`3` tests)
- `stores JWT on registration and revokes on logout` — verifies token persistence in `localStorage`, `POST /api/auth/logout` with `Authorization: Bearer ...`, and token clearance.
- `sends PATCH requests for updateShortUrl and exposes friendly HTTP errors` — verifies `PATCH /api/urls/{shortCode}` JSON payload and user-friendly `503` error mapping.
- `fetches link details and filtered audit logs` — verifies `GET /api/urls/{shortCode}` (`fetchShortUrlDetails`) and `GET /api/audit?page=0&size=10&eventType=URL_UPDATE`.

### 2. [`src/App.test.tsx`](../src/App.test.tsx) (`1` test)
- `renders live system limits, auth controls, and shortener form without AI dots or hyphens` — mocks `GET /api/system/info`, verifies live quotas (`40 per min`, `240 per min`), header/auth buttons (`Sign In`, `Register`, `Shorten URL`), and asserts zero rendered AI dots/hyphens (`—`, `–`, `·`, `•`).

**Total Frontend Tests:** `4` (`2` test files)

---

## Run All Checks Locally

```powershell
cd frontend
npm run build
npm run lint
npm test
```

*(Also executed automatically in GitHub Actions via [`../../.github/workflows/backend-ci-cd.yml`](../../.github/workflows/backend-ci-cd.yml) `frontend-verify` and [`../deployment/ci-cd/github-actions/frontend-ci-cd.yml`](../deployment/ci-cd/github-actions/frontend-ci-cd.yml).)*
