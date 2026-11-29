# 02 — Design System, Theme & Motion Architecture

## 1. Visual Direction (`hero-visual.jpg` Alignment)

All colors, glass surfaces, and typography in [`src/index.css`](../src/index.css) and [`src/App.css`](../src/App.css) derive directly from the custom landing illustration [`src/assets/hero-visual.jpg`](../src/assets/hero-visual.jpg):

- **Background Gradient (`body`):** `linear-gradient(135deg, #060a13 0%, #0d1629 50%, #0b2328 100%)` with `background-attachment: fixed`, layered beneath subtle indigo/emerald radial spotlights and a `56px` architectural grid (`pointer-events: none`).
- **Frosted Glass Surfaces:**
  - `--surface`: `rgba(13, 21, 38, 0.78)` with `backdrop-filter: blur(16px)` and `1px solid rgba(148, 163, 184, 0.16)` hairline borders.
  - `--surface-elevated`: `rgba(19, 30, 52, 0.88)` for active workspace controls.
- **Restrained Accent Hierarchy:**
  - Primary Actions (`--indigo` / `--indigo-hover`): `#6366f1` -> `#818cf8`
  - Routing / Healthy / Indexed States (`--emerald`): `#10b981`
  - Caution / Warning (`--amber`): `#f59e0b`
  - Destructive / Rejected / Denied (`--danger`): `#f87171`

---

## 2. Typography Scale ([`index.html`](../index.html) & [`src/index.css`](../src/index.css))

- **Display Font (`--font-display`):** `'Plus Jakarta Sans', Inter, system-ui, -apple-system, sans-serif` (`h1` fluidly sized via `clamp(2.3rem, 4.4vw, 3.7rem)`, `font-weight: 800`, `letter-spacing: -0.035em`).
- **Body Font (`--font-sans`):** `Inter, system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif` (`16px`, `line-height: 1.6`).
- **Monospace Font (`--font-mono`):** `'JetBrains Mono', ui-monospace, SFMono-Regular, Menlo, monospace` for short codes, URLs, request IDs, IP addresses, and telemetry tags.

---

## 3. Motion, Progressive Loading & Copy Standards

- **Hero Entrance:** `heroRise` (`0.7s`) and `heroVisualIn` (`0.85s`) using `cubic-bezier(0.16, 1, 0.3, 1)`.
- **Scroll Reveal (`useReveal.ts`):** Uses `IntersectionObserver` (`threshold: 0.12`, `rootMargin: '0px 0px -32px 0px'`, disconnecting once visible) to transition `.reveal-block` -> `.is-visible` smoothly without scroll-event jank.
- **Content Loading Shimmer:** `.skeleton-card` and `.skeleton-line` animate a `200%` horizontal shimmer (`shimmerLoad`) while `/api/system/info`, `/api/urls`, `/api/audit`, `/api/ai/ask`, or `GET /api/urls/{shortCode}` resolve.
- **View Transitions:** `slideFadeIn` animates workspace tab changes, Auth Sign In / Register switches, inline Edit drawers, QR previews, and Detail drawers.
- **Reduced Motion Compliance:** `@media (prefers-reduced-motion: reduce)` disables smooth scrolling and collapses animation/transition durations to `0.01ms`.
- **Clean UI Copy Standard:** Static homepage and component copy avoids em-dashes (`—`), en-dashes (`–`), middots (`·`), and bullet characters (`•`), enforced in Vitest (`src/App.test.tsx`).
