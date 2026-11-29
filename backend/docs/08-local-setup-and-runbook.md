# 08 — Local Setup & Troubleshooting Runbook

## Prerequisites

1. **Java 27 JDK** (e.g., `C:\Program Files\Java\jdk-27`)
2. **PostgreSQL 17** running locally on port `5432`
3. **`pgvector` extension** installed in PostgreSQL 17 (`vector.dll` in `lib/` and `vector.control` + SQL scripts in `share/extension/`)
4. **Node.js & npm** (for the React + TypeScript frontend)
5. **Gemini API Key** (from Google AI Studio) or OpenAI / local Ollama

---

## First-Time Local Setup

### Step 1: Prepare PostgreSQL 17 + `pgvector`

Verify `pgvector` files exist at `C:\Program Files\PostgreSQL\17\share\extension\vector.control` and `C:\Program Files\PostgreSQL\17\lib\vector.dll`, then execute in `psql` or pgAdmin:

```sql
CREATE DATABASE urlshorter;
\c urlshorter
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
```

On first backend startup:
- **Flyway** executes `V1__create_short_urls.sql` and `V2__add_users_and_owner.sql` (`users` and `short_urls`), validated by Hibernate (`ddl-auto: validate`).
- **Spring AI JDBC Session Repository** initializes `AI_SESSION` and `AI_SESSION_EVENT`.
- **Spring AI `PgVectorStore`** creates `vector_store` + `HNSW` index when embeddings are enabled.

### Step 2: Configure `.env`

In the repository root `.env`:

```dotenv
AI_PROVIDER=google-genai
AI_EMBEDDING_PROVIDER=google-genai
AI_API_KEY=your-gemini-api-key
AI_CHAT_MODEL=gemini-2.5-flash
AI_EMBEDDING_MODEL=text-embedding-004
AI_EMBEDDING_DIMENSIONS=768

POSTGRES_HOST=localhost
POSTGRES_PORT=5432
POSTGRES_DB=urlshorter
POSTGRES_USER=postgres
POSTGRES_PASSWORD=your-postgres-password
JWT_SECRET=urlshorter-local-dev-jwt-signing-secret-key-2026-change-in-prod
```

### Step 3: Start Backend (`:8080`)

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-27"
.\mvnw.cmd spring-boot:run
```

Verify endpoints:
- Health: `http://localhost:8080/actuator/health`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- AI Status: `http://localhost:8080/api/ai/status`

### Step 4: Start Frontend (`:5173`)

```powershell
cd frontend
npm install
npm run dev
```

Register an account in the UI (`Create Account`) to receive a JWT token and start creating/searching links.

---

## Troubleshooting Runbook

| Symptom | Likely Cause | Fix |
|---|---|---|
| `mvnw.cmd` fails with wrong Java version | System `JAVA_HOME` points to JDK 21 or older | Set `$env:JAVA_HOME = "C:\Program Files\Java\jdk-27"` before running `mvnw.cmd` |
| `401 Unauthorized` on `/api/urls` or `/api/ai/{analyze,ask,chat}` | Missing or expired JWT Bearer token | Register/login via `/api/auth/register` or `/api/auth/login` and pass `Authorization: Bearer <token>` |
| `403 Forbidden` on `GET`/`DELETE /api/urls/{code}` | Link belongs to a different user | Sign in as the user who created that short URL |
| `ERROR: extension "vector" is not available` | `pgvector` not installed in local PostgreSQL 17 | Install `pgvector` into `lib/` and `share/extension/`, restart Postgres, run `CREATE EXTENSION vector;` |
| Flyway / Hibernate schema validation error | Manual DB edit disagrees with `V1`/`V2` | Do not edit tables manually; add a new `V3__*.sql` migration |
| `Connection to localhost:5432 refused` / auth failed | PostgreSQL stopped or wrong password | Start `postgresql-x64-17` service and verify `POSTGRES_PASSWORD` in `.env` |
| `503 Service Unavailable` on `/api/ai/*` | `AI_API_KEY` blank or Resilience4j circuit open | Check `AI_API_KEY` in `.env` or wait `30s` if upstream AI calls tripped the circuit breaker |
| `429 Too Many Requests` with `Retry-After` | Per-IP Bucket4j rate limit exceeded | Wait `Retry-After` seconds, or tune `app.rate-limit.*` |
| `410 Gone` on `GET /{shortCode}` | Link expired (`expiresAt` passed) | Create a new short URL |
| `WeakKeyException` on JWT startup | `JWT_SECRET` shorter than 32 bytes | Set `JWT_SECRET` in `.env` to at least 32 characters |
