# Database backup — plain English guide

## Why this exists (simple words)

Beacon, Project 3 (Resilient Order Fulfillment) and Project 4 (Progressive
Delivery) share **one free Render PostgreSQL database called `beacon-db`**
(each project uses its own tables inside it). Free databases on Render have
an expiry date. If it expires with no backup, all three projects lose their
data at once. A backup is one file that holds a copy of the whole database,
so the data can be put back into a new database later.

No secret is stored in this repo. The database address and password come
from your own environment when you run the script — never commit them,
never paste them into chat, issues or screenshots.

## Take a backup (2 minutes)

1. Install the PostgreSQL client tools once, if you don't have them:
   macOS `brew install libpq`, Ubuntu/Debian `sudo apt install postgresql-client`.
2. In the Render Dashboard open **beacon-db → Connections** and copy the
   **External Database URL**.
3. Run (paste your URL in place of the dots, in your own terminal only):

   ```bash
   DATABASE_URL='postgresql://...' bash scripts/backup-beacon-db.sh
   ```

4. The script writes `backups/beacon-db-<date-time>.dump`, checks the file
   is readable, and writes a `.sha256` checksum beside it.
5. Copy the `.dump` file somewhere private that is **not** this machine
   (for example your personal cloud drive). It contains all project data —
   treat it like a password file. The `backups/` folder is git-ignored.

Do this **before the free database expiry date shown in the Render
dashboard**, and again before any risky schema change. A weekly reminder
until the database moves to a paid/managed plan is a good habit; there is
no automated schedule in the free tier, so this manual step is the backup.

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

## Test your backup

A backup you have never restored is a hope, not a backup. Once, restore it
into a throwaway local database and check the tables are there:

```bash
docker run -d --name backup-test -e POSTGRES_PASSWORD=test -p 55432:5432 postgres:16
pg_restore --no-owner --no-privileges \
  --dbname='postgresql://postgres:test@localhost:55432/postgres' \
  backups/beacon-db-<date-time>.dump
docker exec backup-test psql -U postgres -c '\dt'
docker rm -f backup-test
```

(The `test` password above is only for this local throwaway container.)
