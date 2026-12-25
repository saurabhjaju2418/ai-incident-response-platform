<div align="center">

<img src="assets/project-banner.svg" alt="Animated Beacon — AI Incident Response banner" width="900" />

# Beacon — AI Incident Response

**Turn noisy alerts into a clear, reviewable response.**

Java 25 · Spring Boot 4.2 · Spring AI 2.1 · PostgreSQL · React 19 · Netlify + Render

**Status: ✅ v1.0.0 — all 4 phases shipped and live** (see [ROADMAP.md](ROADMAP.md), [CHANGELOG.md](CHANGELOG.md)). Phase 2 adds Spring AI triage with runbook RAG citations behind human approval. Phase 3 adds an authenticated MCP server (Streamable HTTP at `/mcp`) exposing incident tools to AI agents behind the same human gate. Phase 4 adds observability (Prometheus metrics, OpenTelemetry tracing wiring, correlation IDs), an alert-storm demo, and hardening. With no AI provider key configured, triage runs a deterministic local fallback and labels itself honestly — it never fakes LLM output.

**🚀 Live demo:** [beacon-ctm.pages.dev](https://beacon-ctm.pages.dev) — sign in with `admin` / `demo-admin`. Backend: [beacon-api-2vo2.onrender.com](https://beacon-api-2vo2.onrender.com) (Render free tier; first request can take ~50 seconds while it wakes).

</div>

Beacon accepts alert events, correlates repeats into incidents, keeps an evidence timeline, and records response proposals behind a human approval step. **Approval is recorded, never auto-executed.**

## In simple words (no technical background needed)

**What is Beacon for?** When a website or app breaks, the team that runs it
can receive many warning messages (alerts) at once — often the same warning
repeated again and again. Beacon groups repeated warnings about the same
problem into one clear case, called an **incident**, keeps a timeline of what
happened, suggests fixes, and lets a person approve or reject each suggestion.
Nothing is ever fixed automatically: approving only records the human
decision, and a person still does the fix.

**Who uses it?**

- **Admin** — approves or rejects suggested fixes.
- **Responder** — investigates an incident and suggests fixes.
- **Viewer** — can look at everything, but cannot change anything.

**How to use the live demo, step by step:**

1. Open [beacon-ctm.pages.dev](https://beacon-ctm.pages.dev) and sign in with a
   demo role (pick **Admin** if you want to try approving). The free demo
   server may need 2–3 minutes to wake up; until it answers, the screen shows
   clearly labelled sample data, which is not live.
2. Press **Send demo alert** to create a practice problem.
3. Click the incident card to open it and read its evidence timeline.
4. Press **Run triage** for a simple summary, the likely cause, and suggested
   fixes — or write your own suggested action and why it is safe.
5. As Admin, press **Approve** or **Reject**. The decision is recorded in the
   audit log; nothing runs by itself.

**One example:** the checkout page of a shop becomes very slow at night and
the monitoring system sends the same “checkout is slow” warning 25 times.
Beacon shows **one** incident, not 25 separate problems. A Responder runs
triage and gets suggested fixes with references to the team guidebooks
(runbooks). The Admin approves one, the team applies it themselves, and the
whole story stays in the audit log for later checking.

**What happens in the background, in simple words:** each incoming warning is
checked against problems Beacon already knows; repeats are added to the same
incident instead of starting a new one, and a serious warning can raise the
incident’s importance level. Triage reads the guidebooks and suggests fixes
with references. If no AI service is connected, Beacon uses simple built-in
rules and labels that honestly — it never pretends an AI answered.

The same guide is inside the app: open **Help — what is Beacon, in simple
words** on the sign-in screen or at the top of the console.

## What's built (v1.0.0 — Phases 1–4)

- **Alert ingestion webhook** — `POST /api/alerts`, validation, fingerprint correlation (normalized source+title), severity elevation, reopening resolved incidents, idempotent retries via `externalId`, optional `X-Webhook-Token` auth
- **Incident API** — list, detail with evidence timeline + proposals + audit log, status changes, OpenAPI/Swagger UI at `/swagger-ui.html`
- **Auth + RBAC** — roles `ADMIN` / `RESPONDER` / `VIEWER`. Demo profile: HTTP Basic seeded users (below). `oidc` profile: OAuth2/JWT resource server (`BEACON_OIDC_ISSUER`, roles from the `roles` claim). Only ADMIN can approve/reject proposals
- **Audit log** — append-only record of incident opened, alerts correlated, status changes, proposal created/approved/rejected, with actor
- **React ops console** (`frontend/`) — sign in by role, incident list/detail, evidence timeline, propose + approve/reject, audit view, labelled sample-data fallback if the backend is unreachable
- **Tests** — 16 JUnit + MockMvc integration tests on H2 test profile, passing locally on Java 25 (auth, RBAC, correlation, idempotency, proposal review, audit, fallback triage, citation ranking, triage RBAC, MCP auth/tools/gated writes, metrics security/counters, correlation ID + security headers). Testcontainers/PostgreSQL integration tests are a later hardening step
- **Observability (Phase 4)** — Micrometer business counters (alerts ingested by outcome, incidents created, triage runs, MCP tool calls, proposals created/reviewed) at `/actuator/prometheus` (**ADMIN-only**; `/actuator/health` stays public), console status panel via `GET /api/observability/summary`, `X-Correlation-Id` on every response + in logs, optional structured JSON logs, OpenTelemetry tracing wiring (export off until `OTEL_EXPORTER_OTLP_ENDPOINT` is set — see below), Grafana dashboard + Prometheus scrape config in `docs/` for local use (not hosted on the live demo)
- **AI triage (Phase 2)** — `POST /api/incidents/{id}/triage` (RESPONDER/ADMIN) returns summary, probable cause, suggested severity and suggested actions with runbook citations; suggested actions become PENDING proposals for ADMIN approve/reject and are audit-logged. `GET /api/incidents/{id}/triage` is triage history (VIEWER read-only)
- **Runbook RAG (Phase 2)** — 6 seeded original runbooks chunked by section, embedded and searched by cosine similarity (`GET /api/runbooks/search?q=...`, `GET /api/runbooks`). Embeddings are stored as JSON in PostgreSQL (documented fallback vector store — no pgvector extension needed on free-tier Postgres; cosine computed in-app over the small corpus)
- **Spring AI 2.1** (pairs with Spring Boot 4.2) — set `OPENAI_API_KEY` to activate real provider chat (`OPENAI_CHAT_MODEL`, default `gpt-5-mini`) and embeddings (`OPENAI_EMBEDDING_MODEL`, default `text-embedding-3-small`). Without a key: deterministic local rule engine + hashed-TF embeddings, labelled `local fallback (no AI provider configured)` in API and console. `GET /api/ai/status` reports which mode is live
- **Deployed live** — frontend on Netlify, backend + PostgreSQL on Render (Docker), CORS locked to the Netlify origin. Verified 2026-12-13: backend health `UP`, CORS preflight OK

## MCP server (Phase 3)

Beacon is an MCP server (Spring AI 2.1, Streamable HTTP) at **`/mcp`** — live at
`https://beacon-api-2vo2.onrender.com/mcp`. AI agents (MCP clients) can inspect
incidents and propose actions, but **no MCP tool executes anything**: proposals
stay PENDING until an ADMIN approves, and approval only records the decision.

| Tool | Role | What it does |
|---|---|---|
| `list_incidents` | VIEWER+ | Incidents, newest first (optional limit) |
| `get_incident` | VIEWER+ | Incident + evidence timeline + proposals + audit log |
| `search_runbooks` | VIEWER+ | Runbook RAG search with runbook/section citations |
| `get_triage` | VIEWER+ | Triage history (summary, cause, actions, citations, provider) |
| `ai_status` | VIEWER+ | Real provider vs labelled local fallback |
| `run_triage` | RESPONDER+ | Run triage; suggestions become PENDING proposals |
| `propose_action` | RESPONDER+ | Create a PENDING proposal only |
| `review_proposal` | ADMIN | Approve/reject decision, audit-logged, never executes |

**Security model:** `/mcp` is never unauthenticated (the Spring AI starter adds
no auth of its own, so Beacon's security chain requires it). Auth options:
demo Basic users (above), OIDC JWT in the `oidc` profile, or
`Authorization: Bearer <BEACON_MCP_TOKEN>` — a service token that maps to a
RESPONDER service account (`mcp-service`) which can read and propose but can
**never approve**. Every tool call is rate-limited (60/minute per actor) and
written to the audit log as `MCP_TOOL_CALL`.

Example MCP client config (placeholder token — set the real one only in your
client's secret store and in Render env, never commit it):

```json
{
  "mcpServers": {
    "beacon": {
      "url": "https://beacon-api-2vo2.onrender.com/mcp",
      "headers": { "Authorization": "Bearer <BEACON_MCP_TOKEN>" }
    }
  }
}
```

Clients that support Basic auth can instead use the demo users above. The ops
console also shows this endpoint, tool list and config example.

## Observability (Phase 4)

- **Metrics:** `GET /actuator/prometheus` requires ADMIN (demo: `admin` /
  `demo-admin`). Business counters: `beacon_alerts_ingested_total{outcome}`,
  `beacon_incidents_total`, `beacon_triage_runs_total{provider}`,
  `beacon_mcp_tool_calls_total{tool}`, `beacon_proposals_total{source}`,
  `beacon_proposals_reviewed_total{decision}`, plus standard JVM/HTTP metrics.
  `/actuator/health` and `/actuator/info` stay public; health details are never shown.
- **Console panel:** signed-in console shows version, honest AI mode and live
  counter totals from `GET /api/observability/summary` (VIEWER+; no secrets).
- **Correlation ID:** every response carries `X-Correlation-Id`. Send your own
  (letters/digits/`._-`, max 64) and it is echoed and included in log lines.
- **Structured JSON logs (option):** set `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`
  (or `logstash` / `gelf`). Unset = human-readable text with correlation ID.
- **Tracing:** Spring Boot 4.2 OpenTelemetry starter is wired, but **nothing is
  exported by default**. Set `OTEL_EXPORTER_OTLP_ENDPOINT` (base URL, e.g.
  `http://localhost:4318`) to export traces; sampling via
  `BEACON_TRACING_SAMPLE_RATE` (default `1.0`). OTLP metrics push is separately
  opt-in with `BEACON_OTLP_METRICS_ENABLED=true`.
- **Local Prometheus + Grafana (not hosted live):**

  ```bash
  docker compose --profile observability up --build
  # Prometheus http://localhost:9090 · Grafana http://localhost:3001 (admin/admin)
  # Dashboard "Beacon — AI Incident Response" is auto-provisioned from docs/grafana/
  ```

  Prometheus scrapes with the documented demo admin login
  (`docs/prometheus/prometheus.yml`) — change it together with
  `BEACON_ADMIN_PASSWORD` for any non-demo use.
- **Alert-storm demo:** `bash scripts/alert-storm.sh 25` (local by default;
  non-local targets need `CONFIRM_LIVE=1`) fires 25 copies of one alert and
  shows them correlate into one incident. k6 version:
  `k6 run scripts/alert-storm.k6.js`. Full walkthrough: [docs/DEMO.md](docs/DEMO.md).

## Run everything (one command)

Requirements: Docker Compose.

```bash
docker compose up --build
```

- Ops console: http://localhost:3000
- API: http://localhost:8080 · Health: http://localhost:8080/actuator/health · Swagger: http://localhost:8080/swagger-ui.html

Demo users (change via env vars in any real deployment):

| User | Password (default) | Role |
|---|---|---|
| `admin` | `demo-admin` | ADMIN — can approve/reject |
| `responder` | `demo-responder` | RESPONDER |
| `viewer` | `demo-viewer` | VIEWER — read-only |

Demo incidents are seeded on first run (profile `demo`, on by default). Disable with `SPRING_PROFILES_ACTIVE=prod`.

Example alert webhook:

```bash
curl -X POST http://localhost:8080/api/alerts \
  -H 'Content-Type: application/json' -H 'X-Webhook-Token: <BEACON_WEBHOOK_TOKEN>' \
  -d '{"title":"checkout latency elevated","source":"payments","summary":"p95 latency reached 2.4s","severity":"HIGH","occurredAt":"2026-12-13T08:00:00Z","externalId":"pay-123"}'
```

## Live deployment (Netlify + Render)

| Piece | URL |
|---|---|
| React ops console (Cloudflare Pages) | https://beacon-ctm.pages.dev |
| Spring Boot API (Render free tier) | https://beacon-api-2vo2.onrender.com |
| Health | https://beacon-api-2vo2.onrender.com/actuator/health |

Demo login: `admin` / `demo-admin` (also `responder` / `demo-responder`, `viewer` / `demo-viewer`). Verified live 2026-12-13: health `UP`, CORS verified for the Netlify origin.

**Free-tier wake-up:** Render's free service sleeps after inactivity — the first request can take ~50 seconds. Wait, then refresh.

### Redeploy / your own copy

Netlify hosts only the React frontend; it cannot run the Java backend. The backend + PostgreSQL run on Render.

1. **Render:** Dashboard → New → Blueprint → select this repo (`render.yaml` creates the Docker web service + PostgreSQL, health check `/actuator/health`, generated secrets). Note the service URL.
2. **Netlify:** Add new site → Import from Git → select this repo (`netlify.toml` builds `frontend/`). Set env var `VITE_API_BASE_URL` to the Render URL.
3. **Back on Render:** set `CORS_ALLOWED_ORIGINS` to `https://<your-site>.netlify.app` and redeploy.
4. Sign in on the Netlify site with the demo users above (`render.yaml` sets the same demo passwords; change them in the Render dashboard for any non-demo use — note the console's one-click demo buttons use the documented defaults).

**Free-tier honesty:** Render's free web service sleeps after inactivity — the first request can take 30–60 seconds while it wakes. The console shows clearly-labelled sample data until the backend answers. Free PostgreSQL on Render also has size/expiry limits; check Render's current terms before relying on it.

## Configuration

| Env var | Purpose |
|---|---|
| `DATABASE_URL` / `DATABASE_USER` / `DATABASE_PASSWORD` | PostgreSQL connection (Render sets these from the database) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated frontend origins (Netlify URL in production) |
| `BEACON_WEBHOOK_TOKEN` | Shared secret for alert webhooks (`X-Webhook-Token` header) |
| `BEACON_ADMIN_PASSWORD` / `BEACON_RESPONDER_PASSWORD` / `BEACON_VIEWER_PASSWORD` | Demo user passwords |
| `BEACON_OIDC_ISSUER` + `SPRING_PROFILES_ACTIVE=oidc` | Production JWT auth instead of demo Basic auth |
| `VITE_API_BASE_URL` (frontend, build-time) | Backend URL the console calls |
| `OPENAI_API_KEY` (optional) | Enables real Spring AI triage + provider embeddings. Unset = labelled local fallback |
| `OPENAI_CHAT_MODEL` / `OPENAI_EMBEDDING_MODEL` (optional) | Provider model names (defaults `gpt-5-mini` / `text-embedding-3-small`) |
| `OTEL_EXPORTER_OTLP_ENDPOINT` (optional) | Enables OpenTelemetry trace export to that OTLP base URL. Unset = no export (no-op) |
| `BEACON_TRACING_SAMPLE_RATE` (optional) | Trace sampling probability, default `1.0` |
| `BEACON_OTLP_METRICS_ENABLED` (optional) | `true` also pushes metrics via OTLP (needs the endpoint above). Default `false` |
| `LOGGING_STRUCTURED_FORMAT_CONSOLE` (optional) | `ecs` / `logstash` / `gelf` for structured JSON logs. Unset = text logs with correlation ID |
| `BEACON_MCP_TOKEN` (optional) | Bearer service token for MCP clients at `/mcp` (RESPONDER service account: read + propose, never approve). Unset = Basic/OIDC auth only |

## Architecture

```mermaid
flowchart LR
  A[Alert source] -->|webhook + token| API[Spring Boot API<br/>Java 25 · Boot 4.2]
  C[React console<br/>Netlify] -->|Basic / OIDC JWT| API
  M[MCP client / AI agent] -->|Streamable HTTP /mcp<br/>auth + gated writes| API
  API --> DB[(PostgreSQL<br/>Flyway)]
  API -->|triage: Spring AI or<br/>labelled local fallback| AI[AI provider<br/>only if OPENAI_API_KEY set]
  API -->|/actuator/prometheus<br/>ADMIN-only| P[Prometheus] --> G[Grafana<br/>local profile only]
  API -.->|OTLP traces, only if<br/>OTEL_EXPORTER_OTLP_ENDPOINT set| O[OTel collector]
```

RBAC: VIEWER < RESPONDER < ADMIN (approve). Approval records the human
decision only — nothing auto-executes. Backend + DB on Render (Docker);
OpenAPI at `/swagger-ui.html`.

## Database backup (do this before the free DB expires)

Beacon, Project 3 and Project 4 share one free Render database (`beacon-db`).
One command makes a private copy of the whole database; full plain-English
guide, restore steps and a test-restore recipe: [docs/BACKUP.md](docs/BACKUP.md).

```bash
DATABASE_URL='postgresql://...' bash scripts/backup-beacon-db.sh   # URL from Render dashboard, never commit it
```

List endpoints are capped: `GET /api/incidents` returns at most 100 rows
(same JSON array as before); use `?page=0&size=20` to page through.

## Boundaries

No Kafka, no runbook execution — approval is a recorded human decision only, and AI suggestions never auto-execute. The live demo currently runs the labelled local fallback until an `OPENAI_API_KEY` is set on Render; Grafana/Prometheus are local-profile only (not hosted), tracing exports nothing until an OTLP endpoint is configured, and Render's free tier sleeps after inactivity (first request can take up to ~2 minutes while it wakes). Demo passwords are public by design — change them for any non-demo use. See [ROADMAP.md](ROADMAP.md) and [CHANGELOG.md](CHANGELOG.md).

## License

MIT. See [LICENSE](LICENSE).

## API versioning

In simple words: software that talks to Beacon uses addresses starting with
`/api/v1` — version 1 of the connection rules. The older `/api` addresses
still work, so existing tools do not break; new tools should use `/api/v1`.

All HTTP APIs are versioned in the URL path. The canonical base is **`/api/v1`**
(e.g. `POST /api/v1/alerts`, `GET /api/v1/incidents`, `GET /api/v1/observability/summary`).
The older unversioned `/api/...` routes remain as a **backward-compatible alias** so existing
webhooks and clients keep working; new integrations must use `/api/v1`. Breaking changes will
ship as `/api/v2` alongside v1, never by silently changing v1 behaviour. Role rules are identical
on both prefixes.
