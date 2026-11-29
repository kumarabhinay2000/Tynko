# 05 — Configuration & Environment Guide

Configuration is loaded from [`application.yml`](../src/main/resources/application.yml) and root `.env` (`spring.config.import: optional:file:.env[.properties],optional:file:../.env[.properties]`).

## `.env` Variables

| Variable | Default | Description |
|---|---|---|
| `AI_PROVIDER` | `google-genai` | `google-genai`, `openai`, or `ollama` |
| `AI_EMBEDDING_PROVIDER` | `${AI_PROVIDER}` | `google-genai`, `openai`, or `ollama` |
| `AI_API_KEY` | `""` | API key for Gemini or OpenAI-compatible providers |
| `AI_CHAT_MODEL` | `gemini-2.5-flash` | Chat model name |
| `AI_EMBEDDING_MODEL` | `text-embedding-004` | Embedding model name |
| `AI_EMBEDDING_DIMENSIONS` | `768` | Vector dimension for `pgvector` |
| `OPENAI_BASE_URL` | `https://api.openai.com` | Custom OpenAI-compatible endpoint (Groq, OpenRouter, etc.) |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | Local Ollama endpoint |
| `POSTGRES_HOST` | `localhost` | Local PostgreSQL host |
| `POSTGRES_PORT` | `5432` | Local PostgreSQL port |
| `POSTGRES_DB` | `urlshorter` | Database name |
| `POSTGRES_USER` | `postgres` | Database user |
| `POSTGRES_PASSWORD` | `postgres` | Database password |
| `JWT_SECRET` | dev 64-char default | HS256 JWT signing secret (at least 32 characters; override in production) |

## Key Settings in `application.yml`

- `server.port`: `8080`, `server.shutdown`: `graceful`, `server.forward-headers-strategy`: `framework`, `spring.lifecycle.timeout-per-shutdown-phase`: `20s`
- `logback-spring.xml`: console + `!test` gzipped rolling file logging under `LOG_PATH` (default `logs/`) with `[%X{requestId:-system}]` MDC trace ID
- `management.endpoints.web.exposure.include`: `health,info,metrics,prometheus`
- `app.security.jwt-secret` / `app.security.jwt-expiration-ms` (`86400000` = 24h)
- `spring.ai.session.time-to-live`: `30d`, `spring.ai.session.repository.jdbc.initialize-schema`: `always`
- `app.cleanup.expired-cron`: `"0 */30 * * * *"`
- `app.ai.async-indexing`: `true`, `app.ai.rag.similarity-threshold`: `0.35`
- `app.rate-limit.enabled`: `true` (`ai: 20/min`, `shorten: 40/min`, `redirect: 240/min`)
- `spring.flyway.enabled`: `true`, `baseline-on-migrate`: `true`, `spring.jpa.hibernate.ddl-auto`: `validate`
- `app.cors.allowed-origins`: `http://localhost:5173,http://127.0.0.1:5173`
