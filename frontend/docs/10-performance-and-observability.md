# 10 — Performance, Caching & Frontend Observability

## 1. Production Bundle Footprint (`vite build`)

Generated into `frontend/dist/`:
- `dist/index.html` (`0.84 kB` raw / `0.45 kB` gzip) — App shell HTML
- `dist/assets/index-*.css` (`~18.6 kB` raw / `~4.55 kB` gzip) — Full theme tokens, grid layout, animations
- `dist/assets/index-*.js` (`~288.7 kB` raw / `~88.2 kB` gzip) — React 19, TypeScript app logic, `qrcode`
- `dist/assets/hero-visual-*.jpg` (`~438.8 kB`) — Bespoke landing illustration

---

## 2. HTTP Caching & Compression Strategy

Configured in [`deployment/nginx/conf.d/frontend.conf`](../deployment/nginx/conf.d/frontend.conf) and [`deployment/hosting/_headers`](../deployment/hosting/_headers):

- **Hashed Static Assets (`/assets/**`):** `Cache-Control: public, max-age=2592000, immutable` (`30` days), safe because Vite appends content hashes to filenames.
- **SPA Entrypoint (`index.html`):** `Cache-Control: no-cache, no-store, must-revalidate` so users always load the latest release immediately after deploy.
- **Gzip Compression:** Enabled in [`deployment/nginx/nginx.conf`](../deployment/nginx/nginx.conf) for `text/html`, `text/css`, `application/javascript`, `application/json`, and `image/svg+xml`.

---

## 3. Infrastructure & Synthetic Observability

- **Structured Nginx JSON Access Logs:** [`deployment/nginx/nginx.conf`](../deployment/nginx/nginx.conf) emits JSON access logs including `status`, `request_time`, `upstream_response_time`, `http_x_request_id`, and `http_user_agent` for Loki/ELK ingestion.
- **Nginx Prometheus Exporter:** [`deployment/monitoring/nginx-prometheus-exporter.yml`](../deployment/monitoring/nginx-prometheus-exporter.yml) scrapes `/stub_status` metrics (`nginx_http_requests_total`, active connections) from the frontend Nginx container.
- **Health Endpoint:** Dedicated `/healthz` Nginx location (`access_log off; return 200 "ok\n";`) powers Docker Compose and Kubernetes liveness/readiness probes cleanly without polluting access logs.
- **Lighthouse CI Budgets:** [`deployment/monitoring/lighthouse/lighthouserc.json`](../deployment/monitoring/lighthouse/lighthouserc.json) defines baseline score gates for `performance` (`>= 0.85`), `accessibility` (`>= 0.90`), `best-practices` (`>= 0.90`), and `seo` (`>= 0.85`).
