# 06 — Security, Privacy & Accessibility Controls

## 1. Authentication & Session Hygiene

- **Server-Side Token Invalidation:** Signing out calls `POST /api/auth/logout` (`logoutUser()`), revoking the active JWT `jti` on the Spring Boot backend (`TokenRevocationService`) before removing `urlshorter_jwt` from `localStorage`.
- **Automatic `401` Recovery:** Any `401 Unauthorized` API response triggers `clearStoredToken()` and clears authenticated UI views (`user`, `recentUrls`, `latestResult`, `analysis`) so sensitive owner data never lingers on expired sessions.
- **`localStorage` Awareness:** Token storage avoids sensitive PII persistence outside runtime profile fetch (`GET /api/auth/me`) and wraps storage reads/writes in `try/catch` for restricted iframe/private environments.

---

## 2. XSS, Tabnabbing & Edge Security Headers

- **React Auto-Escaping:** All user-entered URLs, titles, AI summaries, tags, RAG answers, and audit details are rendered via standard React text nodes (`zero` uses of `dangerouslySetInnerHTML`, `innerHTML`, or `eval`).
- **Tabnabbing Prevention:** External short-link redirects use `target="_blank" rel="noopener noreferrer"`.
- **Client-Side Privacy-Preserving QR Codes:** QR PNG generation (`QRCode.toDataURL(...)`) runs 100% locally in the browser using `qrcode` — shortened URLs are never sent to external third-party QR image APIs.
- **Nginx & Hosting Security Headers (`deployment/nginx/conf.d/frontend.conf`, `deployment/hosting/_headers`):**
  - `X-Content-Type-Options: nosniff`
  - `X-Frame-Options: DENY`
  - `Referrer-Policy: strict-origin-when-cross-origin`
  - `Permissions-Policy: camera=(), microphone=(), geolocation=()`
  - `Content-Security-Policy` restricting script/style/font/image/connect origins cleanly while allowing `data:` images for client-generated QR PNG data URLs (`img-src 'self' data:`).

---

## 3. Accessibility & UX Resilience

- Semantic `<header>`, `<nav aria-label>`, `<main>`, `<section>`, `<article>`, and `<footer>` landmarks.
- Accessible tablists (`role="tablist"`, `role="tab"`, `aria-selected`), `role="alert"` error banners, `role="status"` notices, `aria-live="polite"` creation feedback, `.sr-only` accessible form labels, and `aria-label` attributes on icon/action buttons (`Delete {shortCode}`, `Copy {value}`).
- Full support for `@media (prefers-reduced-motion: reduce)` across scroll reveals, skeleton shimmers, and status dots.
