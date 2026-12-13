<div align="center">

<img src="assets/project-banner.svg" alt="Animated Beacon — AI Incident Response banner" width="900" />

# Beacon — AI Incident Response

**Turn noisy alerts into a clear, reviewable response.**

Java 25 · Spring Boot 4.2 · PostgreSQL · React 19 · Netlify + Render

**Status: 🔨 Building — Phase 1 of 4** (see [ROADMAP.md](ROADMAP.md)). This is a working Phase 1 build, not a finished product. AI triage (Phase 2) and the MCP server (Phase 3) are not built yet.

</div>

Beacon accepts alert events, correlates repeats into incidents, keeps an evidence timeline, and records response proposals behind a human approval step. **Approval is recorded, never auto-executed.**

## What's built (Phase 1)

- **Alert ingestion webhook** — `POST /api/alerts`, validation, fingerprint correlation (normalized source+title), severity elevation, reopening resolved incidents, idempotent retries via `externalId`, optional `X-Webhook-Token` auth
- **Incident API** — list, detail with evidence timeline + proposals + audit log, status changes, OpenAPI/Swagger UI at `/swagger-ui.html`
- **Auth + RBAC** — roles `ADMIN` / `RESPONDER` / `VIEWER`. Demo profile: HTTP Basic seeded users (below). `oidc` profile: OAuth2/JWT resource server (`BEACON_OIDC_ISSUER`, roles from the `roles` claim). Only ADMIN can approve/reject proposals
- **Audit log** — append-only record of incident opened, alerts correlated, status changes, proposal created/approved/rejected, with actor
- **React ops console** (`frontend/`) — sign in by role, incident list/detail, evidence timeline, propose + approve/reject, audit view, labelled sample-data fallback if the backend is unreachable
- **Tests** — JUnit + MockMvc integration tests on H2 test profile (auth, RBAC, correlation, idempotency, proposal review, audit). Testcontainers/PostgreSQL integration tests are a later hardening step
- **Deploy-ready** — `netlify.toml` (frontend), `render.yaml` + `Dockerfile` (backend + PostgreSQL), CORS via env var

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

## Deploy (Netlify + Render)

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

## Architecture

```text
Alert source ──webhook──▶ Spring Boot API ──▶ PostgreSQL (Flyway)
                              │  correlation · evidence · proposals · audit
React console (Netlify) ──────┘  RBAC: VIEWER < RESPONDER < ADMIN (approve)
Backend + DB on Render (Docker) · OpenAPI at /swagger-ui.html
```

## Boundaries

No AI/LLM yet (Phase 2), no MCP server yet (Phase 3), no Kafka, no runbook execution — approval is a recorded human decision only. See [ROADMAP.md](ROADMAP.md) for the phased plan and honest status.

## License

MIT. See [LICENSE](LICENSE).
