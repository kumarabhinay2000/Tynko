# 09 — Frontend Architecture Decision Records (ADRs)

## ADR-001: Vanilla CSS Custom Properties Over Heavy UI Component Libraries
- **Decision:** Build the glassmorphic obsidian-to-teal UI with modular CSS variables ([`src/index.css`](../src/index.css), [`src/App.css`](../src/App.css)) rather than Material UI, Chakra UI, or Tailwind runtime generators.
- **Rationale:** Matches [`hero-visual.jpg`](../src/assets/hero-visual.jpg) directly with a tiny stylesheet (`~18.6 kB` uncompressed, `~4.55 kB` gzipped), zero runtime CSS-in-JS overhead, and full control over IntersectionObserver reveals and reduced-motion rules.

## ADR-002: Zero Hardcoded Backend Limits via `/api/system/info`
- **Decision:** Hydrate rate-limit quotas, max URL length, slug min/max lengths, username/password rules, service name, and AI readiness dynamically from `GET /api/system/info` (`fetchSystemInfo()`).
- **Rationale:** Prevents UI validation text or capability badges from drifting out of sync with backend Spring Boot `application.yml` configuration and avoids misleading static metrics.

## ADR-003: Client-Side QR PNG Generation (`qrcode`) Over External QR APIs
- **Decision:** Generate QR data URLs offline inside the browser using `qrcode` (`QRCode.toDataURL(...)`) inside `LinkCard.tsx`.
- **Rationale:** Works offline without third-party network calls, avoids leaking private/custom short URLs to external image endpoints, and enables instant PNG downloads without server compute cost.

## ADR-004: Relative `/api` Paths + Edge Reverse Proxy Separation
- **Decision:** Call relative paths (`/api/auth`, `/api/urls`, `/api/ai`, `/api/audit`, `/api/system`) instead of baking `http://localhost:8080` or staging domains into the compiled bundle.
- **Rationale:** Produces environment-agnostic immutable Docker/static artifacts deployable behind Vite in dev, Nginx in Compose/Kubernetes, or Netlify/Vercel edge rewrites without rebuilding JS.

## ADR-005: Oxlint + Strict `tsc -b` + Vitest Testing Library
- **Decision:** Pair strict TypeScript compilation (`verbatimModuleSyntax`, `erasableSyntaxOnly`, `noUnusedLocals`) with `Oxlint` and `Vitest` (`jsdom`).
- **Rationale:** Catches hook cascading renders (`react/set-state-in-effect`), dead imports, API contract drift, and UI regressions in under `3 seconds`.
