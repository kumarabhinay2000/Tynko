# Backend Documentation Index (`url-shorter-backend`)

Welcome to the engineering documentation for the **AI URL Shortener** backend (`Java 27` · `Spring Boot 4.2.0` · `Spring AI 2.1.0` · `PostgreSQL 17 + pgvector`).

## Documentation Map

| Document | Scope | Audience |
|---|---|---|
| [01-architecture.md](01-architecture.md) | System architecture, layered design, component & request flows | Engineers, Architects, Reviewers |
| [02-api-specification.md](02-api-specification.md) | Complete REST endpoints, request/response schemas, status codes, errors | Frontend, Backend, QA |
| [03-database-and-pgvector.md](03-database-and-pgvector.md) | PostgreSQL `short_urls` + Flyway schema, `pgvector` HNSW index, test H2 isolation | Backend, DBA |
| [04-ai-rag-and-prompts.md](04-ai-rag-and-prompts.md) | Async scraping, chunking, RAG retrieval, structured outputs, `SessionService`, `@Tool` calling | GenAI / Spring AI Engineers |
| [05-configuration-and-env.md](05-configuration-and-env.md) | `.env` & `application.yml` reference, multi-provider switching, rate-limit tunables | DevOps, Developers |
| [06-security-and-reliability.md](06-security-and-reliability.md) | SSRF protection, input validation, Bucket4j rate limiting, graceful degradation | Security, Reviewers |
| [07-testing-and-quality.md](07-testing-and-quality.md) | Unit/integration test suite, Mockito patterns, verification commands | QA, Developers |
| [08-local-setup-and-runbook.md](08-local-setup-and-runbook.md) | Local Windows setup (JDK 27, PostgreSQL 17 + `pgvector`, Flyway), troubleshooting | New Developers, Ops |
| [09-adr-decisions.md](09-adr-decisions.md) | Architecture Decision Records (ADRs) explaining key technical choices | Tech Leads, Interviewers |
| [10-observability-and-metrics.md](10-observability-and-metrics.md) | Actuator endpoints, Micrometer metrics, AI token logging, log patterns | SRE, Backend |
| [11-deployment-and-cicd.md](11-deployment-and-cicd.md) | Executable JAR packaging, CI pipeline stages, production hardening checklist | DevOps, Tech Leads |
| [12-ai-limitations-and-risks.md](12-ai-limitations-and-risks.md) | Prompt injection, SPA scraping bounds, memory/rate-limit limits, cost controls | GenAI Engineers, Security |
| [13-api-examples.md](13-api-examples.md) | Ready-to-run `curl` & PowerShell API examples for every endpoint | QA, Frontend, Developers |
| [CHANGELOG.md](CHANGELOG.md) | Versioned history of backend capabilities and schema milestones | All Contributors |

## Quick Facts

- **Base Package:** `com.urlshorter` (`backend/src/main/java/com/urlshorter`)
- **Runtime:** Java 27, Spring Boot `4.2.0`, Spring AI `2.1.0`
- **Database & Vector Store:** PostgreSQL 17 (Flyway-managed `short_urls`) + `pgvector` (`COSINE_DISTANCE`, `HNSW`, `768` dims default)
- **Interactive Docs:** `http://localhost:8080/swagger-ui.html` (`OpenAPI: /v3/api-docs`)
- **Health Endpoint:** `http://localhost:8080/actuator/health`
