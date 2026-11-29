# 08 — Local Setup, Development & Troubleshooting Runbook

## 1. Prerequisites

- **Node.js `22+`** (LTS) and **npm `10+`**
- Running backend (`url-shorter-backend`) on `http://localhost:8080` for live API interactions (or UI renders in landing-ready state with graceful fallback if backend is offline)

---

## 2. Quick Local Start

```powershell
cd frontend
npm ci
npm run dev
```

- Open **`http://localhost:5173`**
- Local Vite proxy ([`vite.config.ts`](../vite.config.ts)) forwards:
  - `/api/**` -> `http://localhost:8080`
  - `/actuator/**` -> `http://localhost:8080`
  - `/swagger-ui/**` -> `http://localhost:8080`
  - `/v3/**` -> `http://localhost:8080`

Preview built production bundle locally:

```powershell
npm run build
npm run preview
```

---

## 3. Troubleshooting Matrix

| Symptom | Likely Cause | Fix |
|---|---|---|
| Footer `Health` / `API Docs` or `/api/*` shows proxy connection error | Backend `:8080` is stopped | Start backend (`cd backend && .\mvnw.cmd spring-boot:run`) |
| Signed-out unexpectedly after action | Backend restarted with revoked/expired JWT or `401 Unauthorized` | Sign in again via `Sign In` button |
| `503 Service Unavailable` in AI Suggest / Search / Assistant | `AI_API_KEY` is blank in root `.env` or Resilience4j circuit breaker opened | Configure `AI_API_KEY` in `.env` and wait `30s` cooldown |
| `oxlint` warns `react(set-state-in-effect)` | Synchronous `setState` called inside `useEffect` body | Use async helper inside `useEffect` updating state only after `await` |
| TypeScript error `TS6196` or `verbatimModuleSyntax` failure | Runtime import used for TypeScript interface or unused import | Switch to `import type { ... }` and remove unused imports |
| Copy button works on HTTPS/localhost only | `navigator.clipboard` requires secure context in some browsers | Automatic hidden `<textarea>` + `execCommand('copy')` fallback activates |
