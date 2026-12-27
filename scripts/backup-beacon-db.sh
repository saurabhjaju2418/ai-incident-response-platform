#!/usr/bin/env bash
# Backup / export the shared beacon-db PostgreSQL database (Beacon + Project 3
# + Project 4 all live in it — see docs/BACKUP.md). Plain words: this makes one
# file that holds a copy of the whole database, so if the free Render database
# expires (suspension risk 2027-01-12), the data can be restored into a new
# database.
#
# Usage (the connection string comes from YOUR environment, never from git):
#   DATABASE_URL='postgresql://user:pass@host:5432/beacon' bash scripts/backup-beacon-db.sh
#   BACKUP_DIR=/path/to/private/folder bash scripts/backup-beacon-db.sh
#
# Get the value from Render Dashboard -> beacon-db -> Connections ->
# "External Database URL". Never commit it, never paste it into chat/issues.
# This script never prints the URL or the password, and passes it to pg_dump
# through the environment (not the command line), so it does not show up in
# the process list either.
set -euo pipefail
umask 077

if [ -z "${DATABASE_URL:-}" ]; then
  echo "Fix: set DATABASE_URL first (Render Dashboard -> beacon-db -> External Database URL)." >&2
  echo "Example: DATABASE_URL='postgresql://...' bash scripts/backup-beacon-db.sh" >&2
  exit 1
fi
command -v pg_dump >/dev/null 2>&1 || {
  echo "Fix: install PostgreSQL client tools first (pg_dump not found)." >&2
  echo "  macOS: brew install libpq   Ubuntu/Debian: sudo apt install postgresql-client" >&2
  echo "  Windows / no install: use the Docker one-liner in docs/BACKUP.md" >&2
  exit 1
}

# Accept a JDBC-style URL too (jdbc:postgresql://...) by stripping the prefix.
URL="${DATABASE_URL#jdbc:}"
# Render external connections need SSL; add it if the copied URL lacks it.
case "$URL" in
  *render.com*)
    case "$URL" in
      *sslmode=*) ;;
      *\?*) URL="$URL&sslmode=require" ;;
      *) URL="$URL?sslmode=require" ;;
    esac
    ;;
esac

BACKUP_DIR="${BACKUP_DIR:-./backups}"
mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT="$BACKUP_DIR/beacon-db-$STAMP.dump"
PARTIAL="$OUT.partial"
# A failed/interrupted dump must never look like a finished backup.
trap 'rm -f "$PARTIAL"' EXIT

echo "Backing up beacon-db -> $OUT"
# Custom format = compressed, restorable table-by-table with pg_restore.
# --no-owner/--no-privileges so it restores cleanly under a different user.
# NOTE: PGDATABASE alone does NOT accept a full URL (libpq treats it as a
# plain database name - verified by test), so split the URL into PG* env
# vars. That keeps the password out of the process list (ps).
if command -v python3 >/dev/null 2>&1; then
  eval "$(BACKUP_URL="$URL" python3 - <<'PY'
import os, shlex, urllib.parse
u = urllib.parse.urlparse(os.environ["BACKUP_URL"])
q = dict(urllib.parse.parse_qsl(u.query))
vals = {
    "PGHOST": u.hostname or "",
    "PGPORT": str(u.port or 5432),
    "PGUSER": urllib.parse.unquote(u.username or ""),
    "PGPASSWORD": urllib.parse.unquote(u.password or ""),
    "PGDATABASE": urllib.parse.unquote(u.path.lstrip("/")),
    "PGSSLMODE": q.get("sslmode", ""),
}
for k, v in vals.items():
    if v:
        print(f"export {k}={shlex.quote(v)}")
PY
  )"
  pg_dump --format=custom --no-owner --no-privileges --file="$PARTIAL"
else
  # No python3: URL goes on the command line (visible in ps on this machine).
  pg_dump --format=custom --no-owner --no-privileges --file="$PARTIAL" "$URL"
fi

# Prove the file is readable before calling it a backup.
if command -v pg_restore >/dev/null 2>&1; then
  TABLES="$(pg_restore --list "$PARTIAL" | grep -c 'TABLE DATA' || true)"
  if [ "$TABLES" -eq 0 ]; then
    echo "Fix: dump has 0 table-data entries - wrong/empty database? Not saving it as a backup." >&2
    exit 1
  fi
  echo "Verified: archive readable, $TABLES table-data entries."
else
  echo "Warning: pg_restore not found, so the dump could NOT be verified." >&2
  echo "Install the full PostgreSQL client tools and re-run before trusting it." >&2
fi
[ -s "$PARTIAL" ] || { echo "Fix: dump file is empty - not saving it as a backup." >&2; exit 1; }

mv "$PARTIAL" "$OUT"
trap - EXIT
if command -v sha256sum >/dev/null 2>&1; then
  sha256sum "$OUT" > "$OUT.sha256"
  echo "Checksum written: $OUT.sha256"
elif command -v shasum >/dev/null 2>&1; then
  shasum -a 256 "$OUT" > "$OUT.sha256"
  echo "Checksum written: $OUT.sha256"
fi
ls -lh "$OUT"
echo "Done. Keep this file private (it contains all project data) and copy it"
echo "somewhere that is not this machine. Restore steps: docs/BACKUP.md"
