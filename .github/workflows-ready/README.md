# Workflows — ready, one manual step to activate

`ci.yml` in this folder is a complete GitHub Actions workflow, but GitHub
only runs workflows that live in `.github/workflows/`. It is parked here
because the Muse GitHub App cannot push files into `.github/workflows/`
(missing workflows permission) — this is a known platform limit, not a bug
in the file.

**Activate it (free, ~2 minutes, in your browser):**

1. Open <https://github.com/saurabhjaju2418/ai-incident-response-platform>
2. **Add file → Create new file**
3. Type the name exactly: `.github/workflows/ci.yml`
   (typing the `/` characters creates the folders automatically)
4. Open `ci.yml` from this folder, copy **all** of it, paste it in.
5. Commit directly to `main`.
6. Open the **Actions** tab — the first CI run should start and go green.

After that, every push to `main` runs backend tests, the frontend build,
and Docker image builds automatically. CI never deploys and never pushes
images, so the live site cannot change because of CI alone.

Full explanation: [docs/DEPLOYMENT-CI-CD-DOCKER-K8S.md](../../docs/DEPLOYMENT-CI-CD-DOCKER-K8S.md)
