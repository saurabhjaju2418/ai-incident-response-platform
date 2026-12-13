# Beacon demo runbook (v1.0)

A 5-minute walkthrough that shows every shipped phase. Local is fastest;
the live demo works too (first request can take ~50s while Render's free
tier wakes).

## 0. Start (local)

```bash
docker compose up --build            # console :3000, API :8080
docker compose --profile observability up   # + Prometheus :9090, Grafana :3001 (admin/admin)
```

Live instead: https://beacon-incident-console.netlify.app — sign in as
`admin` / `demo-admin`.

## 1. Alert storm → one incident (Phase 1 correlation)

```bash
bash scripts/alert-storm.sh 25       # local default; see script header for live safety
```

25 copies of the same alert become **one** incident with 25 evidence items;
replaying an `externalId` adds nothing (idempotent). Open the incident in the
console to see the evidence timeline and audit log.

## 2. AI triage with citations (Phase 2)

Select an incident → **Run triage**. You get a summary, probable cause,
suggested severity, suggested actions and runbook citations. Suggested
actions appear as PENDING proposals. The provider label is honest: with no
`OPENAI_API_KEY` it says `local fallback (no AI provider configured)`.

## 3. Human gate (Phase 1/2)

As `admin`, approve or reject a proposal. The decision is audit-logged.
Nothing executes — approval records the human decision only. Sign in as
`viewer` and confirm writes are refused.

## 4. MCP tools (Phase 3)

Point any MCP client at `http://localhost:8080/mcp` (live:
`https://beacon-api-2vo2.onrender.com/mcp`) with Basic demo auth or the
`BEACON_MCP_TOKEN` bearer token. Try `list_incidents`, `search_runbooks`,
then `propose_action` — it creates a PENDING proposal, never an execution.
Unauthenticated calls get 401.

## 5. Observability (Phase 4)

- Console **Status & observability** panel: version, AI mode, live counters.
- `curl -u admin:demo-admin localhost:8080/actuator/prometheus | grep beacon_`
  (ADMIN-only; health stays public at `/actuator/health`).
- Grafana (local profile): http://localhost:3001 → *Beacon — AI Incident
  Response* dashboard. Not hosted on the live demo.
- Every response carries `X-Correlation-Id`; send your own and watch it echo
  back and appear in the API logs.
