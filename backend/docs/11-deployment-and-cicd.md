# 11 — Deployment & CI/CD Guide

## 1. Building & Verifying the Production JAR

Run full tests, JaCoCo coverage report, and Checkstyle verification:

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-27"
.\mvnw.cmd clean verify
```

Package executable JAR: `backend/target/url-shorter-backend-0.0.1-SNAPSHOT.jar`.

Run in production using environment variables (`JWT_SECRET`, `AI_API_KEY`, `POSTGRES_*`, `APP_BASE_URL`) and graceful shutdown:

```bash
java -jar url-shorter-backend-0.0.1-SNAPSHOT.jar \
  --APP_BASE_URL=https://sho.rt \
  --AI_PROVIDER=google-genai \
  --AI_API_KEY="$AI_API_KEY" \
  --JWT_SECRET="$JWT_SECRET" \
  --POSTGRES_HOST="$DB_HOST" \
  --POSTGRES_PORT=5432 \
  --POSTGRES_DB=urlshorter \
  --POSTGRES_USER="$DB_USER" \
  --POSTGRES_PASSWORD="$DB_PASSWORD"
```

When receiving `SIGTERM`, `server.shutdown: graceful` allows up to `20s` (`spring.lifecycle.timeout-per-shutdown-phase`) for active requests to complete.

---

## 2. Recommended CI Pipeline Stages

1. **Backend Verify (Compile, Tests, JaCoCo, Checkstyle):**
   ```bash
   cd backend && ./mvnw verify
   ```
2. **Frontend Type-Check, Build & Lint:**
   ```bash
   cd frontend && npm ci && npm run build && npm run lint
   ```
3. **Migration Hygiene Check:**
   Ensure Flyway scripts under `backend/src/main/resources/db/migration/` follow `V<number>__<name>.sql` and never edit previously deployed scripts.
4. **Infrastructure & Pipeline Manifests:**
   - Full Docker, Compose, Nginx, Kubernetes (`readiness`/`liveness` probes), Helm, Jenkins, GitHub Actions, Prometheus/Grafana/Loki/Promtail, Terraform, and systemd configurations live in [`deployment/README.md`](../deployment/README.md).
   - Active GitHub Actions workflow runs from root [`.github/workflows/backend-ci-cd.yml`](../../.github/workflows/backend-ci-cd.yml).
   - Frontend production containerization (`vite build` -> `nginx:1.27-alpine`) lives in [`frontend/Dockerfile`](../../frontend/Dockerfile) + [`frontend/nginx.conf`](../../frontend/nginx.conf).

---

## 3. Production Hardening Checklist

| Setting | Dev Default | Production Recommendation |
|---|---|---|
| `JWT_SECRET` | Local dev placeholder | Inject strong random secret (>= 32 bytes / 256 bits) from secret manager |
| `springdoc.swagger-ui.enabled` / `springdoc.api-docs.enabled` | `true` | Set both to `false` unless restricted behind VPN/auth |
| `management.endpoint.health.show-details` | `always` | Set to `when_authorized` |
| `app.base-url` | `""` | Set canonical public host (e.g., `https://sho.rt`) |
| `app.cors.allowed-origins` | `http://localhost:5173,...` | Set exact production frontend origin(s) |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Keep `validate` |
| `app.rate-limit.enabled` | `true` | Keep `true`; ensure reverse proxy strips/sets trusted `X-Forwarded-For` |
