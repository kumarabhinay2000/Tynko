# 12 — Known Limitations, Tradeoffs & Future Enhancements

## 1. Current Client Limitations & Tradeoffs

- **JWT Storage in `localStorage`:** Keeps stateless cross-origin/API ergonomics simple without CSRF tokens, though strong CSP rules (`deployment/nginx/conf.d/frontend.conf`) remain important against XSS. Future strict cookie deployments could transition to `HttpOnly; SameSite=Lax` cookies.
- **No Offline Service Worker / PWA Cache:** The app relies on live backend APIs (`/api/system/info`, `/api/urls`, `/api/ai/*`, `/api/audit`); only client-side QR generation and static scroll/tab animations work without server round-trips.
- **External Google Fonts Link in `index.html`:** Improves typography (`Plus Jakarta Sans`, `JetBrains Mono`) when online; gracefully falls back to `Inter, system-ui, sans-serif` / `ui-monospace` in air-gapped environments.
- **Browser Visual QA Prerequisite:** Automated DOM/component unit tests run under Vitest (`jsdom`), while live Chromium inspection requires launching Chrome with remote debugging enabled (`chrome://inspect/#remote-debugging`).

---

## 2. Planned Enhancements

- **CSV / JSON Audit & Analytics Export:** Client-side export of filtered saved links and audit logs.
- **Bulk Link Selection:** Multi-select expiry updates or bulk deletion from `Saved Links`.
- **Automated Playwright E2E + Lighthouse CI Gate:** Optional headless Playwright + Lighthouse verification against containerized Compose stack in CI.
