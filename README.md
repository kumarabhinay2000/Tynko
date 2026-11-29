<p align="center">
  <img src="frontend/public/tynko-icon.svg" width="84" height="84" alt="Tynko Logo" />
</p>

<h1 align="center">Tynko - Next-Gen AI Connection Platform & URL Shortener</h1>

<p align="center">
  <b>High-performance, enterprise-grade URL shortener, dynamic QR code studio, and AI link intelligence platform.</b>
  <br />
  Built with <b>Java 27</b>, <b>Spring Boot 4.2.0</b>, <b>Spring AI 2.1.0</b>, <b>PostgreSQL 17 + pgvector</b>, <b>React 19</b>, and <b>TypeScript</b>.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-27-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 27" />
  <img src="https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white" alt="Spring Boot 4.2" />
  <img src="https://img.shields.io/badge/React-19.0-61DAFB?style=for-the-badge&logo=react&logoColor=black" alt="React 19" />
  <img src="https://img.shields.io/badge/TypeScript-5.9-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/PostgreSQL-17_pgvector-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL 17" />
  <img src="https://img.shields.io/badge/Docker-Ready-2496ED?style=for-the-badge&logo=docker&logoColor=white" alt="Docker" />
</p>

---

## 🌟 Key Features

### 🔗 1. Core URL Compression & Custom Slugs
- **Sub-5ms Redirections:** Atomic click counting and high-throughput HTTP 302 redirects with Caffeine local caching.
- **Custom Vanity Slugs:** Create branded short routes like `tynko.link/launch` or `tynko.link/portfolio`.
- **Auto-Expiration:** Set links to auto-deactivate after 1 hour, 24 hours, 7 days, or 30 days (HTTP 410 Gone with scheduled background cleanup).

### ▦ 2. Dynamic QR Code Studio
- **High-Resolution QR Codes:** Auto-generates crisp vector QR codes for every shortened URL.
- **Dual Resolution Network Switcher:** 1-click toggle between PC Localhost and Wi-Fi LAN IP (`192.168.x.x`), allowing immediate smartphone camera scanning and redirection on local networks.
- **Instant PNG Export:** Single-click high-resolution PNG download ready for digital marketing or physical print.

### ⚡ 3. AI Link Intelligence (Groq & Spring AI)
- **Automatic Metadata Extraction:** Summarizes destination websites, categorizes content, and identifies high-converting vanity slug keywords.
- **Safety & Malicious Link Classification:** Classifies target destinations as SAFE or CAUTION with explicit reasoning before users visit.
- **RAG Semantic Search (`/api/ai/ask`):** Uses `pgvector` HNSW index with cosine distance to let users search through their saved links using natural language queries.
- **Interactive AI Assistant (`/api/ai/chat`):** Multi-turn conversational agent with Spring AI `@Tool` calling capabilities that can shorten links, find saved links, and query telemetry.

### 🛡️ 4. Enterprise Security & User Workspaces
- **Stateless JWT Authentication:** Secure login with 24-hour token expiration and server-side token revocation on logout.
- **6-Digit Email OTP Verification:** Cryptographically secure OTPs (`SecureRandom`) sent via SMTP to verify user emails during registration.
- **Token Bucket Rate Limiting:** Enforces granular limits per IP:
  - Shorten: 40 requests / minute
  - Redirect: 240 requests / minute
  - AI Analysis & Chat: 20 requests / minute
- **Security Headers:** Frame-Options (DENY), Content-Type-Options (nosniff), Referrer-Policy, and Permissions-Policy.
- **Immutable Audit Trail:** Logs all critical security events, login attempts, link modifications, and deletions.

---

## 🏗️ System Architecture

```mermaid
graph TD
    Client["User Browser / Mobile Device"] -->|HTTP / HTTPS| Nginx["Nginx Reverse Proxy (:80 / :443)"]
    
    subgraph Frontend["Frontend (React 19 + TypeScript + Vite)"]
        Nginx -->|Static Assets| SPA["Single Page Application"]
        SPA -->|Cuttly-Style Hero Card| URLForm["Shortener & QR Studio"]
        SPA -->|User Workspace| Dashboard["Links, RAG Search & Audit Panel"]
    end
    
    subgraph Backend["Backend (Spring Boot 4.2.0 + Java 27)"]
        Nginx -->|/api/* & /{shortCode}| API["Spring Boot REST API"]
        API --> Security["Spring Security + JWT + OTP Filter"]
        API --> RateLimiter["Token Bucket Rate Limiter"]
        API --> ShortenerService["URL Routing & Redirection Engine"]
        API --> AiService["Spring AI + Groq Engine (gpt-oss-120b)"]
        API --> AuditService["Security Audit Event Vault"]
    end
    
    subgraph Storage["Data & Vector Persistence"]
        ShortenerService -->|CRUD & Fast Index| Postgres[("PostgreSQL 17 Database")]
        AiService -->|HNSW Vector Embeddings| PgVector[("pgvector Extension")]
        ShortenerService -->|In-Memory Hot Cache| Caffeine["Caffeine Local Cache"]
    end
```

---

## 📂 Project Structure

```text
URL_SHORTER/
├── .github/
│   └── workflows/              # GitHub Actions CI/CD pipelines (test, build, docker)
├── backend/
│   ├── deployment/             # Docker, Nginx, Helm, Jenkins & Terraform scripts
│   ├── docs/                   # Architecture documentation and sequence diagrams
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/urlshorter/
│   │   │   │   ├── ai/         # Spring AI RAG, embeddings, tools & chat advisors
│   │   │   │   ├── config/     # Security, CORS, RateLimiter & Caching configs
│   │   │   │   ├── controller/ # REST Endpoints (Auth, URLs, AI, Audit, System)
│   │   │   │   ├── model/      # JPA Entities (Url, User, AuditLog, EmailOtpToken)
│   │   │   │   ├── repository/ # Spring Data JPA repositories + pgvector queries
│   │   │   │   └── service/    # Business logic, URL shortener & OTP services
│   │   │   └── resources/
│   │   │       ├── db/migration/ # Flyway SQL migrations (V1, V2, V3)
│   │   │       └── application.yml # Central backend configuration
│   │   └── test/               # JUnit 5 integration & unit tests (18 tests)
│   ├── mvnw / mvnw.cmd         # Maven Wrapper scripts
│   └── pom.xml                 # Maven dependencies & build plugins
├── frontend/
│   ├── deployment/             # Frontend Dockerfile & Nginx web server configs
│   ├── public/                 # Static assets (Tynko 4K transparent logos, SVGs)
│   ├── src/
│   │   ├── api/                # Typed fetch API client (Auth, URLs, AI, Audit)
│   │   ├── components/         # React components (CuttlySections, QRCard, Modals)
│   │   ├── hooks/              # Custom hooks (useTheme, useReveal)
│   │   ├── types/              # TypeScript interfaces and response schemas
│   │   ├── App.tsx             # Main Application root
│   │   └── App.css             # Fluid styling, dark/light themes & glassmorphism
│   ├── package.json            # Node.js dependencies
│   ├── vite.config.ts          # Vite build and proxy configuration
│   └── vitest.config.ts        # Vitest testing configuration
├── .env.example                # Template environment variables
├── .gitignore                  # Comprehensive Git exclusion rules
└── README.md                   # Project documentation
```

---

## ⚙️ Environment Configuration

Create a `.env` file in the root directory (or use `.env.example` as a starting point):

| Variable | Description | Default / Example |
| :--- | :--- | :--- |
| `POSTGRES_HOST` | PostgreSQL server hostname | `localhost` |
| `POSTGRES_PORT` | PostgreSQL port | `5432` |
| `POSTGRES_DB` | Database name | `urlshorter` |
| `POSTGRES_USER` | Database username | `postgres` |
| `POSTGRES_PASSWORD` | Database user password | `your_secure_password` |
| `JWT_SECRET` | Secret key for signing JWT tokens (min 32 chars) | `your-random-64-char-secret-key` |
| `AI_PROVIDER` | AI Chat model provider (`groq`, `openai`, `ollama`) | `groq` |
| `GROQ_API_KEY` | API Key for Groq Cloud inference | `gsk_...` |
| `GROQ_MODEL` | AI Model identifier | `openai/gpt-oss-120b` |
| `SPRING_MAIL_HOST` | SMTP server host for sending OTP emails | `smtp.gmail.com` |
| `SPRING_MAIL_PORT` | SMTP server port | `587` |
| `SPRING_MAIL_USERNAME` | SMTP account email | `your-email@gmail.com` |
| `SPRING_MAIL_PASSWORD` | SMTP password or app password | `your-app-password` |
| `APP_BASE_URL` | Canonical base URL for short link generation | `http://localhost:8080` |

---

## 🚀 Getting Started Locally

### Prerequisites
- **Java 27 JDK** (or Java 21+)
- **Node.js 20+** and **npm**
- **PostgreSQL 17** with `pgvector` extension enabled

### Step 1: Database Setup
Connect to PostgreSQL and create the database with required extensions:

```sql
CREATE DATABASE urlshorter;
\c urlshorter
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
```

### Step 2: Run the Backend Service
From the repository root:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

The Spring Boot backend will start on **`http://localhost:8080`**.
- **Interactive Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Health Check Endpoint:** `http://localhost:8080/actuator/health`
- **Prometheus Metrics:** `http://localhost:8080/actuator/prometheus`

### Step 3: Run the Frontend Application
In a separate terminal:

```powershell
cd frontend
npm install
npm run dev
```

The Vite dev server will start on **`http://localhost:5173`**.

---

## 🐳 Docker Deployment (Full Stack)

To run the entire system (PostgreSQL + pgvector, Spring Boot backend, React frontend, and Nginx reverse proxy) in a single command:

```powershell
cd backend/deployment/docker
docker-compose up -d --build
```

The complete application will be live at **`http://localhost`**.

---

## 📡 REST API Reference

### Authentication Endpoints
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register/request-otp` | Sends 6-digit OTP to target email | No |
| `POST` | `/api/auth/register/verify-otp` | Verifies OTP and completes registration | No |
| `POST` | `/api/auth/login` | Authenticates user and returns JWT token | No |
| `POST` | `/api/auth/logout` | Revokes active JWT token | Yes |
| `GET` | `/api/auth/me` | Retrieves authenticated user profile | Yes |

### URL Management Endpoints
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/urls` | Shortens a URL (with custom slug & expiration) | Yes |
| `GET` | `/api/urls` | Retrieves paginated saved URLs for the user | Yes |
| `PATCH`| `/api/urls/{shortCode}` | Updates destination or expiration of a link | Yes |
| `DELETE`| `/api/urls/{shortCode}` | Deletes a short URL and vector embedding | Yes |
| `GET` | `/{shortCode}` | Public redirect endpoint (HTTP 302 Found) | No |

### AI & Assistant Endpoints
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/ai/analyze` | AI link safety classification & slug suggestions | Yes |
| `POST` | `/api/ai/ask` | RAG semantic question answering across saved links| Yes |
| `POST` | `/api/ai/chat` | Multi-turn conversational AI tool assistant | Yes |
| `GET` | `/api/ai/status` | Current AI provider and vector store readiness | No |

### System & Telemetry Endpoints
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/system/info` | Quotas, limits, and runtime configuration | No |
| `GET` | `/api/audit` | Paginated security audit trail logs | Yes |
| `GET` | `/actuator/health` | Service liveness and readiness probe | No |

---

## 🧪 Testing & Verification

Run the comprehensive test suites across both backend and frontend:

```powershell
# Run Backend Test Suite (18 tests)
cd backend
.\mvnw.cmd test

# Run Frontend Test Suite (Vitest)
cd frontend
npm test -- --run

# Run Frontend Code Linter (Oxlint)
npm run lint

# Verify Frontend Production Build
npm run build
```

---

## 📄 License
This project is licensed under the MIT License. Built with ❤️ for speed, reach, and privacy.
