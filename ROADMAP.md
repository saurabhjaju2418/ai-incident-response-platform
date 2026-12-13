# Roadmap — Beacon — AI Incident Response

**Status: 🔨 Building (Raw MVP → v1.0)** · Build order and phases below. One project at a time; this repo is built after the previous project ships v1.0, in portfolio order.

## Where it is today (honest)
Raw MVP: alert ingestion, incident correlation, evidence timeline, human-reviewed proposals (Java 21 / Spring Boot 3.4.2, PostgreSQL, Flyway). No UI, no AI, no auth yet.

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
- [ ] Upgrade Java 21 → 25 LTS, Spring Boot 3.4.2 → 4.2
- [ ] Auth + RBAC (OIDC/JWT), audit log
- [ ] Alert ingestion webhook + deduplication/correlation hardening
- [ ] Incident CRUD + evidence timeline API (OpenAPI)
- [ ] React ops console (list, detail, timeline)
- [ ] Tests: unit + Testcontainers integration; CI green

### Phase 2 — AI triage agent
- [ ] Spring AI triage: summary, severity, probable cause
- [ ] RAG over runbooks/logs (pgvector) with citations
- [ ] Human-in-the-loop approve/reject for every suggested action

### Phase 3 — MCP server
- [ ] MCP tools for incidents (read-only), then gated writes
- [ ] Tool contracts, rate limits, audit trail

### Phase 4 — Ship v1.0
- [ ] OpenTelemetry traces + Grafana dashboards
- [ ] Load/chaos demo scenario, demo GIF/video
- [ ] Tag v1.0 release, update portfolio card to Shipped

---
*Maintained by Saurabh Jaju. Roadmap first, then build phase by phase — checkboxes move only when code is merged and CI is green.*
