# Frontend Documentation Index (`LinkVault`)

Welcome to the engineering documentation for the **LinkVault AI URL Shortener** frontend (`React 19.3.1`, `TypeScript ~7.0.2`, `Vite 8.4.0`, `Oxlint 1.94.0`, `Vitest 5.1.2`).

## Documentation Map

| Document | Scope | Audience |
|---|---|---|
| [01-architecture.md](01-architecture.md) | Component hierarchy, data flow, backend-driven bootstrap, proxy routing | Engineers, Architects, Reviewers |
| [02-design-system-and-ui.md](02-design-system-and-ui.md) | Color palette aligned to `hero-visual.jpg`, gradient canvas, typography, animations | Frontend Engineers, Designers |
| [03-components-and-state.md](03-components-and-state.md) | Detailed breakdown of `App`, `AuthPanel`, `LinkCard`, `RagSearchPanel`, `AiChatPanel`, `AuditPanel`, `CopyButton`, `useReveal` | Frontend Engineers |
| [04-api-integration-and-contracts.md](04-api-integration-and-contracts.md) | Complete REST contract (`urlApi.ts`, `url.ts`), Bearer JWT flow, friendly error mapping | Full-Stack, QA |
| [05-configuration-and-build.md](05-configuration-and-build.md) | Vite proxy, Vitest jsdom, strict TypeScript (`tsc -b`), Oxlint rules, production bundle | Build & Release, Developers |
| [06-security-and-accessibility.md](06-security-and-accessibility.md) | Token lifecycle (`POST /api/auth/logout`), XSS guards, Nginx CSP headers, QR privacy, WCAG/reduced-motion | Security, Accessibility Reviewers |
| [07-testing-and-quality.md](07-testing-and-quality.md) | Vitest test suite, Testing Library patterns, TypeScript & Oxlint quality gates | QA, Developers |
| [08-local-setup-and-runbook.md](08-local-setup-and-runbook.md) | Local Node setup, dev server proxies, common error troubleshooting runbook | New Developers, Ops |
| [09-adr-decisions.md](09-adr-decisions.md) | Architecture Decision Records explaining key frontend design and tooling choices | Tech Leads, Interviewers |
| [10-performance-and-observability.md](10-performance-and-observability.md) | Production bundle breakdown, caching headers, Nginx Prometheus exporter & Lighthouse CI budgets | SRE, Performance Engineers |
| [11-deployment-and-cicd.md](11-deployment-and-cicd.md) | Docker non-root Nginx, Compose, Kubernetes, Helm, Terraform, Vercel/Netlify CDN, GitHub Actions, Jenkins | DevOps, Tech Leads |
| [12-limitations-and-roadmap.md](12-limitations-and-roadmap.md) | Known client limitations, session tradeoffs, offline scope, upcoming UI enhancements | Product, Engineering |
| [CHANGELOG.md](CHANGELOG.md) | Versioned history of UI, build, testing, and deployment milestones | All Contributors |

## Quick Facts

- **Framework & Language:** React `19.3.1` + TypeScript `~7.0.2` (ESM, strict mode)
- **Bundler, Linter & Test Runner:** Vite `8.4.0`, Oxlint `1.94.0`, Vitest `5.1.2` + `@testing-library/react` `16.3.3`
- **Client QR Generator:** `qrcode` `1.5.4` (pure client-side canvas/PNG data URLs)
- **Local Dev URL:** `http://localhost:5173` (proxies `/api`, `/actuator`, `/swagger-ui`, `/v3` -> `http://localhost:8080`)
- **Deployment Suite:** [`../deployment/README.md`](../deployment/README.md)
