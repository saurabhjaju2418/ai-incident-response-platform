<div align="center">

<img src="assets/project-banner.svg" alt="Animated Beacon — AI Incident Response banner" width="900" />

# Beacon — AI Incident Response

**Turn noisy alerts into a clear, reviewable response.**

Java 25 · Spring Boot 4.2 · Spring AI 2.1 · PostgreSQL · React 19 · Netlify + Render

**Status: ✅ Phase 1 + Phase 2 + Phase 3 shipped and live — Phase 4 (v1.0) not started** (see [ROADMAP.md](ROADMAP.md)). Phase 2 adds Spring AI triage with runbook RAG citations behind human approval. Phase 3 adds an authenticated MCP server (Streamable HTTP at `/mcp`) exposing incident tools to AI agents behind the same human gate. With no AI provider key configured, triage runs a deterministic local fallback and labels itself honestly — it never fakes LLM output.

**🚀 Live demo:** [beacon-incident-console.netlify.app](https://beacon-incident-console.netlify.app) — sign in with `admin` / `demo-admin`. Backend: [beacon-api-2vo2.onrender.com](https://beacon-api-2vo2.onrender.com) (Render free tier; first request can take ~50 seconds while it wakes).

</div>

Beacon accepts alert events, correlates repeats into incidents, keeps an evidence timeline, and records response proposals behind a human approval step. **Approval is recorded, never auto-executed.**

## What's built (Phase 1 + Phase 2 + Phase 3)

- **Alert ingestion webhook** — `POST /api/alerts`, validation, fingerprint correlation (normalized source+title), severity elevation, reopening resolved incidents, idempotent retries via `externalId`, optional `X-Webhook-Token` auth
- **Incident API** — list, detail with evidence timeline + proposals + audit log, status changes, OpenAPI/Swagger UI at `/swagger-ui.html`
- **Auth + RBAC** — roles `ADMIN` / `RESPONDER` / `VIEWER`. Demo profile: HTTP Basic seeded users (below). `oidc` profile: OAuth2/JWT resource server (`BEACON_OIDC_ISSUER`, roles from the `roles` claim). Only ADMIN can approve/reject proposals
- **Audit log** — append-only record of incident opened, alerts correlated, status changes, proposal created/approved/rejected, with actor
- **React ops console** (`frontend/`) — sign in by role, incident list/detail, evidence timeline, propose + approve/reject, audit view, labelled sample-data fallback if the backend is unreachable
- **Tests** — 13 JUnit + MockMvc integration tests on H2 test profile, passing locally on Java 25 (auth, RBAC, correlation, idempotency, proposal review, audit, fallback triage, citation ranking, triage RBAC, MCP auth/tools/gated writes). Testcontainers/PostgreSQL integration tests are a later hardening step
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
| React ops console (Netlify) | https://beacon-incident-console.netlify.app |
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
| `BEACON_MCP_TOKEN` (optional) | Bearer service token for MCP clients at `/mcp` (RESPONDER service account: read + propose, never approve). Unset = Basic/OIDC auth only |

## Architecture

```text
Alert source ──webhook──▶ Spring Boot API ──▶ PostgreSQL (Flyway)
                              │  correlation · evidence · proposals · audit
React console (Netlify) ──────┘  RBAC: VIEWER < RESPONDER < ADMIN (approve)
Backend + DB on Render (Docker) · OpenAPI at /swagger-ui.html
```

## Boundaries

No Kafka, no runbook execution — approval is a recorded human decision only, and AI suggestions never auto-execute. The live demo currently runs the labelled local fallback until an `OPENAI_API_KEY` is set on Render. See [ROADMAP.md](ROADMAP.md) for the phased plan and honest status.

## License

MIT. See [LICENSE](LICENSE).
