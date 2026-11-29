# 03 — Components, Hooks & State Management

## 1. Root Page (`src/App.tsx`)

`App.tsx` serves both unauthenticated landing visitors and authenticated users on the same page:

- **Sticky Header:** Displays brand prism mark, anchor links (`Overview`, `Workspace`, `Capabilities`), and live auth actions (`Sign In` / `Register` when signed out; `@username` + `Log Out` calling `POST /api/auth/logout` when signed in).
- **Hero Section (`#overview`):** Shows live `aiStatus` badge, headline, live quota/link counters driven from `systemInfo` (`shortenRequestsPerMinute`, `redirectRequestsPerMinute`, `slugMinLength`–`slugMaxLength` / `totalElements` + `totalClicks`), and [`hero-visual.jpg`](../src/assets/hero-visual.jpg).
- **Unified Workspace (`#workspace`):**
  - *Guest View:* Side-by-side URL Shortener preview form + [`AuthPanel`](../src/components/AuthPanel.tsx); clicking **Shorten URL** or **Analyze Preview** smoothly scrolls/focuses Sign In with an inline status notice while preserving typed form inputs in React state across login.
  - *Authenticated View:* Full Shortener form (with custom slug bounds, expiration selector, and `enrichWithAi` checkbox) plus 4 tabbed views (`Saved Links`, `Semantic Search`, `Assistant`, `Audit Log`).
- **Capabilities Section (`#capabilities`):** 4 architecture cards dynamically displaying backend runtime values from `systemInfo`.

---

## 2. Reusable Components

| Component | Props / Responsibility | Key Endpoints Used |
|---|---|---|
| [`AuthPanel.tsx`](../src/components/AuthPanel.tsx) | Toggleable Sign In / Register card with backend `usernameMinLength` / `passwordMinLength` bounds and client/server validation errors | `POST /api/auth/login`, `POST /api/auth/register` |
| [`LinkCard.tsx`](../src/components/LinkCard.tsx) | Displays short URL, safety/RAG/category pills, clicks, `CopyButton`, **Details** refresh panel, offline **QR** PNG preview & download (`qrcode`), inline **Edit** drawer (URL & expiry), and **Delete** | `GET /api/urls/{shortCode}`, `PATCH /api/urls/{shortCode}`, `DELETE /api/urls/{shortCode}` |
| [`RagSearchPanel.tsx`](../src/components/RagSearchPanel.tsx) | Natural-language semantic search across user's `pgvector` index with selectable `topK` (`2`, `4`, `6`, `10`) and dynamic category suggestion chips derived from `recentUrls` | `POST /api/ai/ask` |
| [`AiChatPanel.tsx`](../src/components/AiChatPanel.tsx) | Multi-turn assistant generating a `crypto.randomUUID()` `conversationId` backed by Spring AI `SessionService` and returning clickable tool-created/matched `LinkCard`s | `POST /api/ai/chat` |
| [`AuditPanel.tsx`](../src/components/AuditPanel.tsx) | Paginated table of user security/lifecycle audit records (`eventType`, `outcome`, `targetId`, `requestId`, `ipAddress`, timestamp) with backend-driven `availableEventTypes` dropdown | `GET /api/audit` |
| [`CopyButton.tsx`](../src/components/CopyButton.tsx) | Clipboard copy helper using `navigator.clipboard.writeText` with hidden `<textarea>` `execCommand('copy')` fallback | Browser Clipboard API |

---

## 3. Custom Hook (`src/hooks/useReveal.ts`)

- Accepts an optional IntersectionObserver `threshold` (default `0.12`).
- Safely checks `typeof window !== 'undefined'` and `typeof IntersectionObserver === 'undefined'` (falling back to visible immediately in non-DOM/SSR environments).
- Sets `isVisible = true` inside the observer callback (compliant with React 19 `react/set-state-in-effect` lint rules) and disconnects immediately for single-shot reveal performance.
