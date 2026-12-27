# Database backup — plain English guide

## Why this exists (simple words)

Beacon, Project 3 (Resilient Order Fulfillment) and Project 4 (Progressive
Delivery) share **one free Render PostgreSQL database called `beacon-db`**
(each project uses its own tables inside it). Free databases on Render have
an expiry date — for `beacon-db` the free database is at risk of suspension
on **2027-01-12** unless it is upgraded or exported. If it expires with no
backup, all three projects lose their data at once. A backup is one file
that holds a copy of the whole database, so the data can be put back into a
new database later. **Take the first backup well before 2027-01-12.**

What is inside the one backup file (all of it, in one go):

| Project | Tables |
| --- | --- |
| Beacon | `incidents`, `evidence`, `action_proposals`, `audit_log`, `runbooks`, `runbook_chunks`, `triage_results` |
| Project 3 | `fulfillment_orders`, `order_lines`, `idempotency_records`, `outbox_events` |
| Project 4 | `releases`, `metric_evaluations` |
| All | Flyway migration history tables |

No secret is stored in this repo. The database address and password come
from your own environment when you run the script — never commit them,
never paste them into chat, issues or screenshots.

## Take a backup (2 minutes)

1. Install the PostgreSQL client tools once, if you don't have them:
   macOS `brew install libpq`, Ubuntu/Debian `sudo apt install postgresql-client`,
   Windows: install PostgreSQL from postgresql.org (client tools are enough)
   or use the Docker option below — no install needed if Docker is present.
2. In the Render Dashboard open **beacon-db → Connections** and copy the
   **External Database URL**.
3. Run (paste your URL in place of the dots, in your own terminal only):

   ```bash
   DATABASE_URL='postgresql://...' bash scripts/backup-beacon-db.sh
   ```

   Tip: type a space before the command so most shells keep it out of
   history, and run `unset DATABASE_URL` afterwards if you exported it.
   The script adds `sslmode=require` automatically for Render hosts,
   writes to a `.partial` file first (a failed dump never looks like a
   finished backup), and never prints the URL or password.
4. The script writes `backups/beacon-db-<date-time>.dump`, checks the file
   is readable (it must contain table data — an empty dump is rejected),
   and writes a `.sha256` checksum beside it.
5. Copy the `.dump` file somewhere private that is **not** this machine
   (for example your personal cloud drive). It contains all project data —
   treat it like a password file. The `backups/` folder is git-ignored.
   Later, verify the copy is intact with `sha256sum -c <file>.dump.sha256`
   (macOS: `shasum -a 256 -c <file>.dump.sha256`).

### No pg_dump? Docker option (zero install, zero spend)

```bash
mkdir -p backups
docker run --rm -e DATABASE_URL -v "$PWD/backups:/backups" postgres:16 \
  sh -c 'pg_dump --format=custom --no-owner --no-privileges \
    --file="/backups/beacon-db-$(date -u +%Y%m%dT%H%M%SZ).dump" "$DATABASE_URL"'
```

(Set `DATABASE_URL` in your shell first; `-e DATABASE_URL` passes it
through without typing the secret in the command.) Then verify with
`docker run --rm -v "$PWD/backups:/backups" postgres:16 pg_restore --list /backups/<file>.dump`.

Do this **before 2027-01-12**, and again before any risky schema change. A
weekly reminder until the database moves to a paid/managed plan is a good
habit; there is no automated schedule in the free tier, so this manual
step is the backup.

## Restore into a new database

1. Create a new PostgreSQL database (Render, Neon, Supabase, or local Docker)
   and copy its connection URL.
2. Restore (this recreates every table and row from the backup file):

   ```bash
   pg_restore --no-owner --no-privileges --dbname='postgresql://...' backups/beacon-db-<date-time>.dump
   ```

3. Point each service at the new database by updating its environment
   (`DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` on Render) and
   redeploy. Flyway will see the schema already exists and start normally.
4. Verify: open each app and check the old incidents / orders / releases
   are visible, and `GET /actuator/health` returns `UP`.

## Restore drill — test your backup

A backup you have never restored is a hope, not a backup. Once, restore it
into a throwaway local database and check the tables and rows are there:

```bash
docker run -d --name backup-test -e POSTGRES_PASSWORD=test -p 55432:5432 postgres:16
pg_restore --no-owner --no-privileges \
  --dbname='postgresql://postgres:test@localhost:55432/postgres' \
  backups/beacon-db-<date-time>.dump
docker exec backup-test psql -U postgres -c '\dt'
docker exec backup-test psql -U postgres -c \
  "select 'incidents', count(*) from incidents
   union all select 'fulfillment_orders', count(*) from fulfillment_orders
   union all select 'releases', count(*) from releases;"
docker rm -f backup-test
```

Pass = all tables from the table above are listed and the counts look like
the live apps. (The `test` password above is only for this local throwaway
container.) No Docker? Restore into a free Neon/Supabase project instead
and run the same two queries in its SQL editor, then delete the project.
