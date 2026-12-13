# Beacon v1.0.0 — AI Incident Response

Turn noisy alerts into a clear, reviewable response. All four roadmap phases
shipped and deployed live.

**Live demo:** https://beacon-incident-console.netlify.app (sign in
`admin` / `demo-admin`) · **API + MCP:** https://beacon-api-2vo2.onrender.com
· **MCP endpoint:** https://beacon-api-2vo2.onrender.com/mcp
(Render free tier: first request can take ~50s while it wakes.)

## What's in v1.0.0
- **Alert correlation** — webhook ingestion, fingerprint dedup (50 warnings →
  1 incident), severity elevation, reopen on new alert, idempotent retries.
- **Evidence timeline + audit log** — every alert, status change, proposal
  and review recorded with actor.
- **AI triage + runbook RAG (Spring AI 2.1)** — summary, probable cause,
  suggested severity/actions with runbook citations. Suggestions become
  PENDING proposals; ADMIN approve/reject only; **nothing auto-executes**.
  With no `OPENAI_API_KEY`, triage runs a deterministic, honestly-labelled
  local fallback — it never fakes LLM output.
- **MCP server** — 8 authenticated tools (Streamable HTTP) for AI agents:
  read tools for VIEWER+, gated propose/triage for RESPONDER+, ADMIN-only
  review, rate limits, full audit trail.
- **Observability** — Prometheus business metrics (ADMIN-only scrape, public
  health), OpenTelemetry tracing wiring (export off until an OTLP endpoint
  is configured), correlation IDs, optional JSON logs, Grafana dashboard +
  local Prometheus/Grafana compose profile, alert-storm demo scripts.
- **Stack** — Java 25 LTS, Spring Boot 4.2, Spring AI 2.1, PostgreSQL +
  Flyway, React 19 console, Netlify + Render deployment, 16/16 tests.

## Honest limitations
Local-fallback AI until a provider key is set; Grafana/Prometheus local-only
(not hosted); free-tier sleep; demo passwords are public by design.

Full detail: README.md, ROADMAP.md, CHANGELOG.md, docs/DEMO.md.
