# Frontend Deployment & DevOps Suite (`url-shorter-frontend`)

Complete production containerization, non-root Nginx serving, Kubernetes orchestration, Helm chart, Terraform IaC, CDN static hosting headers/rewrites, CI/CD pipelines, and performance monitoring for the **LinkVault React 19 + TypeScript + Vite 8** SPA.

---

## Directory Map

```text
frontend/deployment/
├── README.md                                  # This frontend deployment guide
├── docker/
│   ├── Dockerfile                             # Multi-stage Node 22 build + non-root nginx-unprivileged:1.27-alpine (:8080)
│   ├── Dockerfile.dockerignore                # Excludes node_modules/, dist/, docs/, deployment/ from Docker context
│   ├── docker-compose.yml                     # Standalone frontend container + nginx-prometheus-exporter
│   └── .env.docker.example                    # Frontend Docker Compose environment template
├── nginx/
│   ├── nginx.conf                             # Non-root PID (/tmp), gzip compression, JSON access logging, worker tuning
│   └── conf.d/frontend.conf                   # SPA try_files, 30d immutable assets, CSP/XSS headers, /healthz, /api/ + /{shortCode} proxy
├── kubernetes/
│   ├── namespace.yaml                         # url-shorter namespace
│   ├── configmap.yaml                         # Frontend Nginx ConfigMap & upstream config
│   ├── deployment.yaml                        # Non-root Deployment (2 replicas, startup/readiness/liveness /healthz probes, emptyDir tmp)
│   ├── service.yaml                           # ClusterIP Service (:80 -> :8080)
│   ├── ingress.yaml                           # NGINX Ingress with TLS (cert-manager) & security annotations
│   ├── hpa.yaml                               # HorizontalPodAutoscaler (2..6 pods)
│   └── pdb.yaml                               # PodDisruptionBudget (minAvailable: 1)
├── helm/url-shorter-frontend/
│   ├── Chart.yaml                             # Helm v2 chart definition
│   ├── values.yaml                            # Parameterized deployment/ingress values
│   └── templates/                             # Deployment, Service, ConfigMap, and Ingress templates
├── ci-cd/
│   ├── github-actions/frontend-ci-cd.yml      # GitHub Actions: tsc, vite build, Oxlint, Vitest, GHCR Docker push, Trivy scan, Helm deploy
│   └── jenkins/Jenkinsfile                    # Declarative Jenkins pipeline with Node 22, Vitest, Docker, Trivy, Helm
├── hosting/
│   ├── vercel.json                            # Vercel security headers, API/redirect rewrites, and SPA fallback
│   ├── netlify.toml                           # Netlify build command, security headers, API proxies, and SPA fallback
│   ├── _headers                               # Cloudflare Pages / Netlify static security & caching headers
│   └── _redirects                             # Static CDN /api proxy & SPA index rewrite rules
├── monitoring/
│   ├── nginx-prometheus-exporter.yml          # Prometheus scrape config for Nginx stub_status exporter (:9113)
│   └── lighthouse/lighthouserc.json           # Lighthouse CI performance, accessibility, best-practices, and SEO score assertions
└── terraform/
    ├── main.tf                                # Kubernetes namespace & Helm release automation
    ├── variables.tf
    └── outputs.tf
```

---

## Quick Usage Guides

### 1. Build & Run Standalone Non-Root Frontend Container

```bash
# Build from frontend/ context using hardened non-root Dockerfile (:8080)
docker build -f frontend/deployment/docker/Dockerfile -t url-shorter-frontend:latest frontend

# Or run with Nginx Prometheus Exporter via Docker Compose
cd frontend/deployment/docker
cp .env.docker.example .env
docker compose --env-file .env up -d --build
```

- **Frontend UI (Compose):** `http://localhost:3001` (or `BACKEND_UPSTREAM` proxying `/api/` & `/{shortCode}`)
- **Health Endpoint:** `http://localhost:3001/healthz`
- **Nginx Prometheus Metrics:** `http://localhost:9113/metrics`

*(Note: For full-stack Docker Compose with Postgres, Backend, Monitoring & Gateway Nginx on port `80`, see [`../../backend/deployment/docker/docker-compose.yml`](../../backend/deployment/docker/docker-compose.yml).)*

### 2. Kubernetes (`kubectl`) & Helm

```bash
kubectl apply -f frontend/deployment/kubernetes/namespace.yaml
kubectl apply -f frontend/deployment/kubernetes/configmap.yaml
kubectl apply -f frontend/deployment/kubernetes/deployment.yaml
kubectl apply -f frontend/deployment/kubernetes/service.yaml
kubectl apply -f frontend/deployment/kubernetes/ingress.yaml
kubectl apply -f frontend/deployment/kubernetes/hpa.yaml
kubectl apply -f frontend/deployment/kubernetes/pdb.yaml

# Or via Helm:
helm upgrade --install url-shorter-frontend frontend/deployment/helm/url-shorter-frontend \
  --namespace url-shorter --create-namespace
```

### 3. CI/CD Pipelines & Terraform

- **GitHub Actions:** Active root workflow at [`../../.github/workflows/frontend-ci-cd.yml`](../../.github/workflows/frontend-ci-cd.yml) (plus `frontend-verify` inside [`backend-ci-cd.yml`](../../.github/workflows/backend-ci-cd.yml)).
- **Jenkins:** Point a Pipeline job to `frontend/deployment/ci-cd/jenkins/Jenkinsfile` (configure Node tool `Node22` and registry credentials).
- **Terraform:** `cd frontend/deployment/terraform && terraform init && terraform plan`.
