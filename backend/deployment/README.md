# Backend Deployment & DevOps Suite (`url-shorter-backend`)

Complete production deployment, containerization, orchestration, reverse proxy, CI/CD, infrastructure-as-code, and observability setup for the **Java 27 + Spring Boot 4.2 + Spring AI 2.1 + PostgreSQL 17 (`pgvector`)** backend.

---

## Directory Map

```text
backend/deployment/
├── README.md                                  # This deployment guide
├── docker/
│   ├── Dockerfile                             # Multi-stage Java 27 build + non-root runtime image
│   ├── Dockerfile.dockerignore                # Excludes target/, docs/, .env from build context
│   ├── docker-compose.yml                     # Full stack: backend + frontend + pgvector (init-db) + nginx + prometheus + alertmanager + grafana + loki + promtail
│   ├── init-db/01-init-extensions.sql         # Enables PostgreSQL vector, hstore, uuid-ossp on fresh Compose volumes
│   └── .env.docker.example                    # Docker Compose environment template
├── nginx/
│   ├── nginx.conf                             # Global Nginx performance, gzip, rate-limit, and logging settings
│   └── conf.d/urlshorter.conf                 # Reverse proxy routing / -> frontend SPA, /api/ & /{shortCode} -> backend, and TLS template
├── kubernetes/
│   ├── namespace.yaml                         # url-shorter namespace
│   ├── configmap.yaml                         # Non-secret environment configuration
│   ├── secret.example.yaml                    # Secret template (DB password, AI_API_KEY, JWT_SECRET)
│   ├── postgres-pgvector-statefulset.yaml     # PostgreSQL 17 + pgvector StatefulSet, PVC, init SQL & Service
│   ├── backend-deployment.yaml                # Spring Boot Deployment (2 replicas, probes, graceful shutdown)
│   ├── backend-service.yaml                   # ClusterIP Service (:80 -> :8080)
│   ├── ingress.yaml                           # NGINX Ingress with TLS & proxy timeouts
│   ├── hpa.yaml                               # HorizontalPodAutoscaler (2..8 pods)
│   ├── pdb.yaml                               # PodDisruptionBudget (minAvailable: 1)
│   └── networkpolicy.yaml                     # NetworkPolicy restricting DB & app traffic
├── helm/url-shorter-backend/
│   ├── Chart.yaml                             # Helm v2 chart definition
│   ├── values.yaml                            # Configurable deployment values
│   └── templates/                             # Parameterized Deployment, Service & ConfigMap
├── ci-cd/
│   ├── github-actions/backend-ci-cd.yml       # GitHub Actions: Maven verify, GHCR Docker push, Trivy scan, deploy
│   └── jenkins/Jenkinsfile                    # Declarative Jenkins pipeline with JDK 27, JaCoCo, Checkstyle, Trivy
├── monitoring/
│   ├── prometheus/
│   │   ├── prometheus.yml                     # Scrape targets (Spring Boot, Prometheus, Nginx)
│   │   └── alert-rules.yml                    # Alertmanager rules (5xx spike, down, latency, AI circuit open, 429)
│   ├── alertmanager/alertmanager.yml          # Alert routing & notification receivers
│   ├── grafana/
│   │   ├── provisioning/datasources/datasources.yml
│   │   ├── provisioning/dashboards/dashboards.yml
│   │   └── dashboards/url-shorter-observability.json
│   └── loki/
│       ├── loki-config.yml                    # Log aggregation storage & schema config
│       └── promtail-config.yml                # Docker container log shipper pushing logs to Loki
├── terraform/
│   ├── main.tf                                # Kubernetes namespace + Helm release automation
│   ├── variables.tf
│   └── outputs.tf
└── systemd/
    └── url-shorter-backend.service            # Bare-metal Linux systemd unit file
```

---

## Quick Usage Guides

### 1. Docker Compose (Full Stack with Nginx + Postgres `pgvector` + Prometheus + Grafana)

```bash
cd backend/deployment/docker
cp .env.docker.example .env
# Edit .env and set AI_API_KEY, POSTGRES_PASSWORD, JWT_SECRET, GRAFANA_ADMIN_PASSWORD
docker compose --env-file .env up -d --build
```

Exposed endpoints:
- **Nginx Entrypoint:** `http://localhost` (serves React SPA on `/`, proxies `/api/` and `/{shortCode}` redirects to backend `:8080`)
- **Backend Direct:** `http://localhost:8080/actuator/health`
- **Grafana:** `http://localhost:3000` (auto-provisioned Prometheus + Loki + dashboard)
- **Prometheus:** `http://localhost:9090` (scrapes `/actuator/prometheus`, pre-wired with `micrometer-registry-prometheus` & `resilience4j-micrometer`)
- **Alertmanager:** `http://localhost:9093`
- **Loki + Promtail:** Ships `urlshorter-*` container logs (including `[requestId]` MDC labels) into Grafana Loki.

### 2. Kubernetes (`kubectl`)

```bash
kubectl apply -f backend/deployment/kubernetes/namespace.yaml
kubectl apply -f backend/deployment/kubernetes/configmap.yaml
# Create secret.yaml from secret.example.yaml with real base64/string secrets first
kubectl apply -f backend/deployment/kubernetes/secret.example.yaml
kubectl apply -f backend/deployment/kubernetes/postgres-pgvector-statefulset.yaml
kubectl apply -f backend/deployment/kubernetes/backend-deployment.yaml
kubectl apply -f backend/deployment/kubernetes/backend-service.yaml
kubectl apply -f backend/deployment/kubernetes/ingress.yaml
kubectl apply -f backend/deployment/kubernetes/hpa.yaml
kubectl apply -f backend/deployment/kubernetes/pdb.yaml
kubectl apply -f backend/deployment/kubernetes/networkpolicy.yaml
```

### 3. Helm

```bash
helm upgrade --install url-shorter-backend backend/deployment/helm/url-shorter-backend \
  --namespace url-shorter --create-namespace
```

### 4. CI/CD Pipelines

- **GitHub Actions:** Already mirrored at root [`.github/workflows/backend-ci-cd.yml`](../../.github/workflows/backend-ci-cd.yml) (source template in `backend/deployment/ci-cd/github-actions/backend-ci-cd.yml`).
- **Jenkins:** Point a Jenkins Pipeline job to `backend/deployment/ci-cd/jenkins/Jenkinsfile` (configure JDK 27 tool `JDK27`, Docker credentials, and optional kubeconfig).

### 5. Terraform (Kubernetes + Helm Provisioning)

```bash
cd backend/deployment/terraform
terraform init
terraform plan -var="ai_api_key=..." -var="jwt_secret=..." -var="postgres_password=..."
terraform apply
```
