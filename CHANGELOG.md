# Changelog

All notable changes to Beacon — AI Incident Response. Dates are Asia/Dubai.

## [1.0.0] — 2026-12-13

Phase 4 (observability + hardening) completes the roadmap. Live demo:
https://beacon-incident-console.netlify.app · API/MCP:
https://beacon-api-2vo2.onrender.com (`/mcp`).

### Added
- Micrometer business metrics: alerts ingested (created/correlated/duplicate),
  incidents created, triage runs (provider vs local fallback), MCP tool calls,
  proposals created/reviewed. Prometheus registry at `/actuator/prometheus`.
- OpenTelemetry tracing wiring via the Spring Boot 4.2 starter. Export is
  off/no-op until `OTEL_EXPORTER_OTLP_ENDPOINT` is set; OTLP metrics push is
  separately opt-in (`BEACON_OTLP_METRICS_ENABLED`).
- `X-Correlation-Id` request correlation (echoed in responses, in log lines),
  optional structured JSON logs (`LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`).
- Grafana dashboard (`docs/grafana/beacon-dashboard.json`), Prometheus scrape
  config (`docs/prometheus/prometheus.yml`), and a Docker Compose
  `observability` profile (local only — not hosted on the live demo).
- Alert-storm demo: `scripts/alert-storm.sh` + `scripts/alert-storm.k6.js`
  (local by default; non-local targets require `CONFIRM_LIVE=1`) and the
  walkthrough in `docs/DEMO.md`.
- Console status & observability panel (version, honest AI mode, live
  counters) backed by `GET /api/observability/summary`.

### Changed / hardened
- `/actuator/prometheus` and `/actuator/metrics` are ADMIN-only;
  `/actuator/health` + `/actuator/info` stay public, health details never shown.
- Security headers: frame denial, content-type nosniff, no-referrer,
  restrictive permissions policy.
- Version 1.0.0 (API, MCP server, console). README architecture is now a
  Mermaid diagram; honest limitations documented.

### Honest limitations
- Live AI still runs the labelled local fallback until `OPENAI_API_KEY` is
  set on Render. Grafana/Prometheus are not hosted live. Render free tier
  sleeps (~50s wake). No demo GIF/video yet. Git tag `v1.0.0` / GitHub
  Release still needs the manual UI step (see ROADMAP) — the version in
  code is 1.0.0 regardless.

## [0.4.0] — 2026-12-13 (Phase 3)
- Authenticated MCP server (Streamable HTTP `/mcp`, 8 tools, gated writes,
  rate limits, audit trail; no tool executes actions). Tests 13/13.

## [0.3.0] — 2026-12-13 (Phase 2)
- Spring AI 2.1 triage + runbook RAG with citations behind human approval;
  honest labelled local fallback with no provider key. Tests 10/10.

## [0.2.0] — 2026-12-13 (Phase 1)
- Java 25 / Spring Boot 4.2 core: auth+RBAC, audit log, alert
  correlation/dedup, evidence timeline, human-reviewed proposals, React ops
  console. Deployed live on Netlify + Render. Tests 5/5.
