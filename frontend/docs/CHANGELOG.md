# Frontend Changelog

Notable frontend milestones for **LinkVault** (`url-shorter-frontend`).

## [0.5.0] — Industry Docs, Complete Deployment Suite & Full Backend Integration

### Added
- **Engineering Docs (`frontend/docs/`) & Detailed `frontend/README.md`:** Documented architecture, design system, component state, API contracts, build/tooling, security & accessibility, testing/Oxlint, local runbook, ADRs, performance/observability, CI/CD deployment, and limitations.
- **Deployment & DevOps Suite (`frontend/deployment/` + `.github/workflows/frontend-ci-cd.yml`):** Added non-root Nginx Dockerfile (`8080`), Compose stack, hardened Nginx configs, Kubernetes manifests (`Deployment`, `Service`, `Ingress`, `HPA`, `PDB`), Helm chart, Jenkinsfile, GitHub Actions workflow, Vercel/Netlify/CDN `_headers`/`_redirects`, Prometheus exporter + Lighthouse CI config, and Terraform.
- **Complete API Wiring:** Connected `GET /api/urls/{shortCode}` (`LinkCard` Details refresh panel), `GET /api/audit?eventType=` backend-driven filter (`AuditPanel`), `ShortenRequest.enrichWithAi` form toggle, `RagAskRequest.topK` selector, Vite `/actuator` + `/swagger-ui` + `/v3` dev proxies, and removed unused `fetchAiStatus()`.

---

## [0.4.0] — Full-Page Gradient Redesign, QR Codes, Link Editing & Vitest

### Added
- **Executive Landing & Workspace UI:** Rebuilt `App.tsx`, `index.css`, and `App.css` around custom illustration `hero-visual.jpg` (`Plus Jakarta Sans` / `Inter` / `JetBrains Mono`, midnight-navy to ocean-teal gradient, `useReveal` scroll animations, skeleton loaders, zero hardcoded metrics, zero AI dots/hyphens).
- **Dynamic Runtime Integration (`GET /api/system/info`, `POST /api/auth/logout`, `GET /api/audit`):** Added `AuditPanel`, `SystemInfoResponse`, server-side JWT revocation on logout, keyword filter bar, `PATCH` inline link editing, offline PNG QR generation (`qrcode`), and Vitest test suite (`urlApi.test.ts`, `App.test.tsx`).

---

## [0.1.0] — Initial React + TypeScript + Vite SPA

### Added
- Initialized React 19 + TypeScript + Vite 8 application with `AuthPanel`, `LinkCard`, `RagSearchPanel`, `AiChatPanel`, `CopyButton`, and `Oxlint` static checks.
