# Beacon — CI/CD, Docker and Kubernetes, in plain English

This guide explains, step by step, how Beacon is built, tested and deployed:
on your own computer with Docker, on a local Kubernetes cluster, and live on
Cloudflare Pages + Render. **Everything here is zero-spend.** Nothing in this
guide needs a paid plan, a paid registry, or a credit card.

> Plain English first, technical detail after — every section starts with
> "what this means for you" before any command.

---

## 1. The words, in simple language

| Word | Simple meaning | Beacon example |
| --- | --- | --- |
| **CI** (Continuous Integration) | A robot that checks every code change: "does it still build? do tests pass?" | GitHub Actions runs Maven tests + frontend build + Docker builds on each push |
| **CD** (Continuous Delivery/Deployment) | The robot (or you) putting a checked change live | Cloudflare Pages redeploys the console; Render redeploys the API |
| **Docker image** | A sealed box with the app + everything it needs to run | `beacon-api` image = Java 25 + the Beacon jar |
| **Container** | One running copy of that box | The API container listening on port 8080 |
| **Docker Compose** | One file that starts several boxes together locally | `docker-compose.yml`: Postgres + API + console |
| **Kubernetes (K8s)** | A manager that keeps boxes running, restarts crashed ones, and routes traffic | `k8s/` manifests: namespace, deployments, services |
| **Pod** | Kubernetes' unit: one or more containers running together | One API pod, one frontend pod, one Postgres pod |
| **Deployment** | "Keep N copies of this pod running, update them safely" | `beacon-api` deployment, 1 replica |
| **Service** | A stable internal address for pods (pods come and go, the address stays) | `beacon-api:8080`, `postgres:5432` inside the cluster |
| **ConfigMap / Secret** | Settings (ConfigMap) and passwords (Secret) kept outside the image | `beacon-config`, `beacon-secrets` |
| **Probe** | A health question K8s asks again and again: "are you alive? ready for traffic?" | `/actuator/health/liveness` and `/readiness` |
| **Ingress** | The front door that routes outside web traffic to services | Optional `beacon.local` → frontend + `/api` → API |
| **Registry** | A warehouse for images (Docker Hub, GHCR) | Not used today — images are built locally / by Render. GHCR is free for public repos if ever needed, with approval first |
| **Rollback** | Going back to the previous working version when a deploy is bad | See §8 — Cloudflare, Render, Compose and K8s each have one |

## 2. What is live today (the real setup)

```text
Visitor's browser
      │
      ▼
Cloudflare Pages  ──  https://beacon-ctm.pages.dev        (glass console, static files, free)
      │  browser calls the API directly (VITE_API_BASE_URL, set at build time)
      ▼
Render (free)     ──  beacon-api web service, Docker      (Spring Boot API, sleeps when idle)
      │
      ▼
Render (free)     ──  beacon-db PostgreSQL
```

- API paths: **`/api/v1/...` is the canonical path**; `/api/...` is kept as a
  working alias. New code and docs should use `/api/v1`.
- Health: `GET /actuator/health` (Render's health check path, see `render.yaml`).
- Free-tier truth: the Render service sleeps after inactivity, so the first
  request can take 30–60 seconds. That is expected, not a bug. Also check the
  free database's expiry date in the Render dashboard and export a backup
  before it — free databases are not kept forever.
- No AI key is required: without `OPENAI_API_KEY` the API uses its labelled
  local fallback and never calls a paid provider.

## 3. The full flow, from code change to live

```text
You change code
   │  git push to main
   ▼
CI (GitHub Actions, after the one-time activation in §7)
   ├─ backend:  mvn verify            (tests must pass)
   ├─ frontend: npm ci + npm run build
   └─ docker:   build both images + validate YAML   (build only, no push)
   │  green = safe to deploy. CI itself never deploys.
   ▼
CD (today: platform auto-deploy / manual, both free)
   ├─ Cloudflare Pages rebuilds the console from the repo
   └─ Render rebuilds the API image from ./Dockerfile
   ▼
Verify (§9 checklist) ── bad? ──► Rollback (§8)
```

Locally the same images run through Compose (§4) or Kubernetes (§5), so
"works on my machine" and "works live" use the same boxes.

## 4. Step by step — run Beacon locally with Docker

**What this means for you:** one command starts the database, the API and the
console on your own computer. Nothing leaves your machine, cost is zero.

Prerequisite: Docker Desktop (or Docker Engine + Compose plugin) installed
and running. Check with `docker --version` and `docker compose version`.

1. Clone and enter the repo:
   ```bash
   git clone https://github.com/saurabhjaju2418/ai-incident-response-platform.git
   cd ai-incident-response-platform
   ```
2. Build and start everything:
   ```bash
   docker compose -f docker-compose.yml up --build
   ```
   First run downloads base images and Maven dependencies — a few minutes is
   normal. Later runs reuse the cache.
3. Open the console: <http://localhost:3000>
4. Check the API health: <http://localhost:8080/actuator/health>
   (expect `{"status":"UP"}` or similar).
5. Optional — real AI triage: stop, then start with your key in the shell
   (never commit it): `OPENAI_API_KEY=sk-... docker compose -f docker-compose.yml up`
6. Stop everything: `Ctrl+C`, then
   `docker compose -f docker-compose.yml down`
   Your local data stays in the `beacon-data` volume. Add `-v` to `down`
   **only** if you want to delete that local database completely.

Notes:

- `compose.yaml` (older file) describes the same stack plus an optional
  Prometheus/Grafana observability profile. Use one file, not both at once.
  `docker-compose.yml` is the documented one.
- Local passwords in the compose file (`beacon-local-only`) are for your
  machine only. Never reuse them anywhere reachable by other people.
- The API image runs as a non-root user and has a Docker `HEALTHCHECK`
  against `/actuator/health`; `docker ps` shows `(healthy)` when ready.

## 5. Step by step — run Beacon on local Kubernetes (kind or minikube)

**What this means for you:** the same boxes, but managed by Kubernetes on
your laptop — the way big systems run, for learning and demos, still free.
Pick **one** of kind or minikube; you do not need both.

Prerequisites: Docker running, plus `kubectl`, plus kind
(<https://kind.sigs.k8s.io>) or minikube (<https://minikube.sigs.k8s.io>).

1. Create a local cluster:
   ```bash
   kind create cluster --name beacon
   # OR:  minikube start
   ```
2. Build the two images (frontend must point at where your **browser** can
   reach the API — for the port-forward below that is `localhost:8080`):
   ```bash
   docker build -t beacon-api:local .
   docker build -t beacon-frontend:local \
     --build-arg VITE_API_BASE_URL=http://localhost:8080 ./frontend
   ```
3. Load the images into the cluster (they exist only on your machine):
   ```bash
   kind load docker-image beacon-api:local beacon-frontend:local --name beacon
   # OR minikube:  minikube image load beacon-api:local
   #               minikube image load beacon-frontend:local
   ```
4. Create the namespace and the **real** secret (your values, never committed;
   `k8s/secret.example.yaml` is only a labelled template):
   ```bash
   kubectl apply -f k8s/namespace.yaml
   kubectl -n beacon create secret generic beacon-secrets \
     --from-literal=DATABASE_PASSWORD='choose-a-local-password' \
     --from-literal=POSTGRES_PASSWORD='choose-a-local-password' \
     --from-literal=BEACON_ADMIN_PASSWORD='choose-one' \
     --from-literal=BEACON_RESPONDER_PASSWORD='choose-one' \
     --from-literal=BEACON_VIEWER_PASSWORD='choose-one'
   ```
   (`DATABASE_PASSWORD` and `POSTGRES_PASSWORD` must match — the API logs
   into Postgres with them.)
5. Deploy everything:
   ```bash
   kubectl apply -k k8s/
   kubectl -n beacon get pods -w    # wait until all are Running / Ready
   ```
6. Reach it from your browser (two terminals, or background one):
   ```bash
   kubectl -n beacon port-forward svc/beacon-frontend 3000:80
   kubectl -n beacon port-forward svc/beacon-api 8080:8080
   ```
   Open <http://localhost:3000> and
   <http://localhost:8080/actuator/health>.
7. Look around / debug:
   ```bash
   kubectl -n beacon get all
   kubectl -n beacon logs deploy/beacon-api
   kubectl -n beacon describe pod -l app=beacon-api
   ```
8. Clean up when done:
   ```bash
   kubectl delete namespace beacon
   kind delete cluster --name beacon     # or: minikube stop
   ```

Optional Ingress: `k8s/ingress.yaml` routes `beacon.local` → console and
`/api` → API, but only works if the cluster has an ingress controller
(kind/minikube add-on). It is commented out of `k8s/kustomization.yaml` on
purpose; port-forward above needs no add-on.

What the manifests give you: non-root API, dropped Linux capabilities,
CPU/memory requests + limits, readiness/liveness probes on the Actuator
health endpoints, config in a ConfigMap, passwords only in a Secret, and a
1 Gi persistent volume for Postgres. This is a local/demo setup — a real
production cluster also needs backups, TLS, and a managed database.

## 6. Step by step — deploy live (Cloudflare Pages + Render, free)

**What this means for you:** the console is static files on Cloudflare; the
API is a Docker service on Render with its Postgres. Both redeploy from this
repo. No step here should ask for payment — if a screen asks you to upgrade,
stop and re-check; the free path exists.

### 6a. API on Render

1. Render dashboard → **New → Blueprint** → select this repo. Render reads
   `render.yaml` and creates `beacon-api` (Docker, `./Dockerfile`, health
   check `/actuator/health`) and `beacon-db` (Postgres), wiring
   `DATABASE_URL/USER/PASSWORD` automatically.
2. Confirm env vars in the service's **Environment** tab:
   `CORS_ALLOWED_ORIGINS` includes `https://beacon-ctm.pages.dev`;
   `BEACON_WEBHOOK_TOKEN` / `BEACON_MCP_TOKEN` are generated values;
   demo login passwords are the documented demo ones (change them for any
   non-demo use). `OPENAI_API_KEY` stays unset unless you want real AI
   triage (that is the only potentially paid item — your choice, your key).
3. Deploy: pushing to `main` triggers a rebuild if auto-deploy is on;
   otherwise **Manual Deploy → Deploy latest commit**.
4. Verify: open `https://<your-render-service>.onrender.com/actuator/health`
   (first hit may take 30–60 s while the free service wakes).

### 6b. Console on Cloudflare Pages

1. Cloudflare dashboard → **Workers & Pages → Create → Pages → Connect to Git**
   → select this repo.
2. Build settings: framework preset **Vite** (or none), root directory
   `frontend`, build command `npm run build`, output directory `dist`.
3. Environment variable (build-time): `VITE_API_BASE_URL` = your Render API
   URL from §6a (no trailing slash). Changing it needs a redeploy — it is
   baked into the static files at build time.
4. Deploy, then open <https://beacon-ctm.pages.dev> and run the §9 checklist.
   If the console loads but data fails, check `CORS_ALLOWED_ORIGINS` on
   Render first — that is the usual cause.

## 7. Step by step — switch CI on (one manual paste)

**What this means for you:** the workflow file is ready in
`.github/workflows-ready/ci.yml`, but GitHub only runs workflows inside
`.github/workflows/`, and the Muse GitHub App is not allowed to push files
there. So this one file needs a human paste in the browser — after that, CI
is automatic and free for this public repo.

1. Open the repo on github.com → **Add file → Create new file**.
2. Name it exactly `.github/workflows/ci.yml` (slashes create the folders).
3. Paste the **full** contents of `.github/workflows-ready/ci.yml`, commit
   to `main`.
4. Open the **Actions** tab and watch the first run go green.
5. From then on, every push/PR to `main` runs: backend tests (`mvn verify`),
   frontend build, both Docker image builds, and YAML validation.
   CI never deploys and never pushes images — live cannot change from CI.

Optional later, **only with your explicit approval**: publish images to GHCR
(free for public repos) so clusters can pull instead of building. That adds
a `packages: write` permission and a push step; it is deliberately not in
the workflow today.

## 8. Rollback — going back when a deploy is bad

**What this means for you:** every path has an "undo". Prefer rollback first,
debug second — users get the working version back fast.

- **Cloudflare Pages:** Pages project → **Deployments** → pick the last good
  deployment → **Rollback to this deployment**. Instant, no rebuild.
- **Render API:** service → **Deploys** → last good deploy → **Rollback**
  (or redeploy that commit). Note: database migrations (Flyway) do **not**
  roll back automatically — if a bad deploy changed the schema, restore from
  a database backup; take one before risky schema changes.
- **Local Compose:** `docker compose -f docker-compose.yml down`, check out
  the previous commit (`git checkout <good-sha>`), `up --build` again.
- **Kubernetes:** `kubectl -n beacon rollout undo deployment/beacon-api`
  (same for `beacon-frontend`); check with
  `kubectl -n beacon rollout status deployment/beacon-api`.
- **Code:** `git revert <bad-commit>` and push — keeps history honest,
  unlike force-pushing. Then CI + platform redeploy carry the fix live.

## 9. Verify checklist (after every deploy)

- [ ] <https://beacon-ctm.pages.dev> loads, glass UI renders, no blank screen
- [ ] Sign-in works with the documented demo login; Help/About section visible
- [ ] Incident list loads real API data (not stuck on a spinner after the
      Render free-tier wake-up wait)
- [ ] API health: `GET /actuator/health` on the Render URL returns UP
- [ ] An `/api/v1/...` call succeeds from the browser (Network tab, no CORS error)
- [ ] Theme (Dark/System/Day) and language picker still work
- [ ] GitHub Actions CI is green for the deployed commit
- [ ] No secret values in the commit diff (`git show` — passwords/keys absent)

Local equivalents: console on `localhost:3000`, health on
`localhost:8080/actuator/health`, `docker ps` shows `(healthy)`, or
`kubectl -n beacon get pods` shows all Ready.

## 10. Secrets — the rules

- Real secrets live only in: Render env vars, GitHub Actions secrets (if ever
  needed), a local Kubernetes Secret you create with `kubectl`, or your shell.
  **Never in git** — `k8s/secret.example.yaml` contains only `CHANGE_ME`.
- Demo passwords in `render.yaml`/README are public demo logins by design
  (proposals never auto-execute). Change them before any non-demo use.
- If a real secret ever lands in a commit, rotate it immediately — deleting
  the file later does not un-publish it.

## 11. Zero-spend summary

| Piece | Service | Cost |
| --- | --- | --- |
| Console hosting | Cloudflare Pages free | ₹0 / $0 |
| API + Postgres | Render free (`beacon-api`, `beacon-db`) | $0 (sleeps when idle; watch DB expiry) |
| CI | GitHub Actions (public repo) | $0 |
| Images | Built locally / by Render; no registry push | $0 |
| Local K8s | kind or minikube on your laptop | $0 |
| AI triage | Local fallback by default | $0 unless you add your own `OPENAI_API_KEY` |

## 12. Troubleshooting quick table

| Symptom | Likely cause | Fix |
| --- | --- | --- |
| Console loads, data never arrives | Render asleep, or CORS | Wait 60 s and retry; check `CORS_ALLOWED_ORIGINS` includes the Pages origin |
| `ImagePullBackOff` in K8s | Cluster can't see `beacon-*:local` | Re-run the `kind load` / `minikube image load` step (§5.3) |
| API pod `CrashLoopBackOff` | DB password mismatch / DB not ready | Check secret values match; `kubectl -n beacon logs deploy/beacon-api` |
| Compose port already in use | Something else on 3000/5432/8080 | Stop it, or change the left-hand port in `docker-compose.yml` |
| CI not running | Workflow still in `workflows-ready/` | Do the one-time paste in §7 |
| Health check failing on Render | App still booting / DB unreachable | Check Render logs; confirm `DATABASE_*` env vars exist |

## 13. Files added by this plan

```text
Dockerfile                         API image (multi-stage, non-root, healthcheck)
frontend/Dockerfile                console image (unprivileged nginx, healthcheck)
.dockerignore, frontend/.dockerignore
docker-compose.yml                 full local stack in one command
k8s/namespace.yaml                 beacon namespace
k8s/configmap.yaml                 non-secret settings
k8s/secret.example.yaml            template only — CHANGE_ME, never real values
k8s/postgres.yaml                  PVC + Postgres deployment + service
k8s/api.yaml                       API deployment + service (probes, resources)
k8s/frontend.yaml                  console deployment + service (probes, resources)
k8s/ingress.yaml                   optional front door (needs ingress controller)
k8s/kustomization.yaml             kubectl apply -k k8s/
.github/workflows-ready/ci.yml     CI workflow, ready for the §7 paste
.github/workflows-ready/README.md  why it is parked + activation steps
docs/DEPLOYMENT-CI-CD-DOCKER-K8S.md  this guide
```
