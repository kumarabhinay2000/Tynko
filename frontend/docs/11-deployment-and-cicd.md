# 11 — Deployment, Hosting & CI/CD Guide

Complete containerization, Nginx, Kubernetes, Helm, Terraform, static hosting CDN configs, and CI/CD pipelines live under [`frontend/deployment/`](../deployment/README.md).

## 1. Deployment Models

1. **Full-Stack Docker Compose (Gateway Nginx + Frontend + Backend + Postgres + Monitoring):**
   - [`../../backend/deployment/docker/docker-compose.yml`](../../backend/deployment/docker/docker-compose.yml) builds `frontend` using root [`../Dockerfile`](../Dockerfile) (`:80`) behind Gateway Nginx ([`urlshorter.conf`](../../backend/deployment/nginx/conf.d/urlshorter.conf)), routing `/` -> React SPA and `/api/` + `/{shortCode}` -> Spring Boot backend.
2. **Standalone Hardened Frontend Docker & Kubernetes (`:8080`, Non-Root):**
   - [`../deployment/docker/Dockerfile`](../deployment/docker/Dockerfile) compiles the Vite bundle with Node `22-alpine` and runs `nginxinc/nginx-unprivileged:1.27-alpine` on port `8080` (`UID 101`, non-root) — compatible with Kubernetes `runAsNonRoot: true`, `HPA`, and `PDB`.
3. **Kubernetes (`kubectl`), Helm & Terraform:**
   - Raw manifests under `frontend/deployment/kubernetes/` (`namespace`, `configmap`, `deployment`, `service`, `ingress`, `hpa`, `pdb`).
   - Helm chart at `frontend/deployment/helm/url-shorter-frontend/` and Terraform stack at `frontend/deployment/terraform/`.
4. **Managed Edge / Static CDN Hosting (Vercel / Netlify / Cloudflare Pages):**
   - Rewrites and CSP security headers in `frontend/deployment/hosting/` (`vercel.json`, `netlify.toml`, `_headers`, `_redirects`).

---

## 2. CI/CD Pipelines

- **Full-Stack PR/Main Verification:** [`../../.github/workflows/backend-ci-cd.yml`](../../.github/workflows/backend-ci-cd.yml) runs `frontend-verify` (`npm ci && npm run build && npm run lint && npm test`).
- **Dedicated Frontend Container & Release Workflow:** [`../../.github/workflows/frontend-ci-cd.yml`](../../.github/workflows/frontend-ci-cd.yml) (mirrored in `frontend/deployment/ci-cd/github-actions/frontend-ci-cd.yml`) executes Node 22 build/lint/test, uploads `dist/` artifacts, builds & pushes the GHCR image, runs Trivy vulnerability scan, and optionally rolls out Helm.
- **Jenkins:** Declarative pipeline at [`../deployment/ci-cd/jenkins/Jenkinsfile`](../deployment/ci-cd/jenkins/Jenkinsfile).
