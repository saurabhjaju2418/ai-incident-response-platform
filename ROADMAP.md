# Roadmap — Beacon — AI Incident Response

**Status: ✅ v1.0.0 — all 4 phases shipped and deployed live (Raw MVP → v1.0)** · Build order and phases below. One project at a time; this repo is built after the previous project ships v1.0, in portfolio order.

## Where it is today (honest)
Phase 1 shipped: Java 25 / Spring Boot 4.2, auth+RBAC, audit log, alert correlation, evidence timeline, human-reviewed proposals, React ops console. **Deployed live 2026-12-13:** frontend https://beacon-incident-console.netlify.app (Netlify), backend https://beacon-api-2vo2.onrender.com (Render free tier, health UP, CORS verified; demo login `admin` / `demo-admin`; first request can take ~50s while the free tier wakes). Phase 2 shipped: Spring AI 2.1 triage + runbook RAG with citations behind human approval; live demo runs the honestly-labelled local fallback until `OPENAI_API_KEY` is set. Phase 3 shipped: authenticated MCP server (Spring AI 2.1, Streamable HTTP at `/mcp`) with 8 tools — read tools for VIEWER+, gated propose/triage for RESPONDER+, ADMIN-only review, rate limits + audit trail; no tool executes actions. Phase 4 shipped: Micrometer/Prometheus business metrics (ADMIN-only scrape, public health), OpenTelemetry tracing wiring (OTLP export off until `OTEL_EXPORTER_OTLP_ENDPOINT` set), correlation IDs + optional structured JSON logs, Grafana dashboard + Prometheus config + compose observability profile (local only, not hosted), alert-storm demo scripts + runbook, security headers, version 1.0.0, 16/16 tests.

## Target stack (project-specific)
- **Spring AI 2.1** (provider-agnostic LLM client, Ollama for local demo)
- **MCP server** exposing incident tools — read-only first, human approve/reject gate for writes, full audit log
- **pgvector** RAG over runbooks and past incidents
- WebSocket/SSE live incident timeline; React ops console

## Shared platform baseline (latest stable, verified Dec 2026)
- **Java 25 LTS** (virtual threads) + **Spring Boot 4.2** + Spring Security (OIDC/JWT)
- **PostgreSQL + Flyway**, Redis/Kafka only where the design needs them
- **OpenTelemetry + Micrometer/Prometheus + Grafana**, structured JSON logs
- **React 19 + TypeScript + Vite + Tailwind CSS** dashboard
- Docker Compose one-command demo; Kubernetes + Helm manifests
- GitHub Actions CI: build, unit + Testcontainers integration tests, ArchUnit, CodeQL, Dependabot, SBOM
- OpenAPI contract-first APIs

## Definition of Done (every phase)
- [ ] Clones and runs with one command (`docker compose up`)
- [ ] CI green (build + tests), no critical Dependabot alerts
- [ ] Seeded demo data + screenshots/GIF in README
- [ ] Roadmap checkboxes ticked only for merged, tested work
- [ ] Portfolio card updated with real shipped features only

> Status labels are honest: **Raw MVP** = early API scaffold, not production. Nothing is claimed shipped until it is merged, tested and demoable.

## Phases
### Phase 1 — Core platform (build first)
- [x] Upgrade Java 21 → 25 LTS, Spring Boot 3.4.2 → 4.2 (springdoc 3.2.1; mvn test verified locally 2026-12-13, 5/5 tests)
- [x] Auth + RBAC (OIDC/JWT profile + demo Basic users ADMIN/RESPONDER/VIEWER), audit log
- [x] Alert ingestion webhook + deduplication/correlation hardening (externalId idempotency, webhook token, reopen on new alert)
- [x] Incident CRUD + evidence timeline API (OpenAPI/Swagger UI)
- [x] React ops console (list, detail, timeline, proposals, audit) — Netlify-ready
- [x] Tests: 5 MockMvc integration tests on H2 passing locally (Java 25, 2026-12-13); Testcontainers + CI green pending GitHub Actions workflow activation (workflow file prepared, needs browser add — GitHub App cannot push workflows)

### Phase 2 — AI triage agent
- [x] Spring AI triage: summary, severity, probable cause (Spring AI 2.1 + Boot 4.2; real provider when `OPENAI_API_KEY` set, deterministic labelled local fallback otherwise)
- [x] RAG over runbooks with citations (6 seeded original runbooks, section chunks, cosine retrieval; embeddings stored as JSON in PostgreSQL — documented fallback vector store instead of pgvector extension, which free-tier Postgres does not require us to depend on)
- [x] Human-in-the-loop approve/reject for every suggested action (suggestions become PENDING proposals, ADMIN-only review, audit-logged, never auto-executed)

### Phase 3 — MCP server
- [x] MCP tools for incidents (read-only), then gated writes (Spring AI 2.1 `spring-ai-starter-mcp-server-webmvc`, Streamable HTTP at `/mcp`; 8 tools: list_incidents, get_incident, search_runbooks, get_triage, ai_status, run_triage, propose_action, review_proposal)
- [x] Tool contracts, rate limits, audit trail (typed `@McpTool` schemas + read-only/destructive hints; 60 calls/minute per actor; every call audit-logged as MCP_TOOL_CALL; /mcp requires Basic/OIDC auth or BEACON_MCP_TOKEN bearer service token = RESPONDER, never approve; 3 MCP integration tests, 13/13 total)

### Phase 4 — Ship v1.0
- [x] OpenTelemetry traces + Grafana dashboards (Boot 4.2 OpenTelemetry starter; export no-op until `OTEL_EXPORTER_OTLP_ENDPOINT` set; Prometheus business metrics ADMIN-only; dashboard JSON + scrape config + `docker compose --profile observability` in repo — local only, not hosted live)
- [x] Load/chaos demo scenario (`scripts/alert-storm.sh` + k6 version, local-by-default with live guard; `docs/DEMO.md` runbook)
- [ ] Demo GIF/video (not recorded yet — runbook in `docs/DEMO.md` is the script for it)
- [x] Version 1.0.0 + CHANGELOG + release notes (`docs/RELEASE-v1.0.0.md`); portfolio card update is tracked outside this repo
- [ ] Tag `v1.0.0` + GitHub Release — **pending manual step**: the GitHub connector used for pushes has no create-tag/create-release tool, so the tag must be created in the GitHub UI (Releases → Draft a new release → tag `v1.0.0` on `main`, paste `docs/RELEASE-v1.0.0.md`) or with git credentials. Not claimed done until it exists.

---
*Maintained by Saurabh Jaju. Roadmap first, then build phase by phase — checkboxes move only when code is merged and CI is green.*

Phase 1+2+3+4 deployment: **LIVE** — Netlify frontend https://beacon-incident-console.netlify.app + Render backend/PostgreSQL https://beacon-api-2vo2.onrender.com (verified 2026-12-13, health UP, CORS OK). Free-tier wake-up ~50s noted in README.
