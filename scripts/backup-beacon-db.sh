#!/usr/bin/env bash
# Backup / export the shared beacon-db PostgreSQL database (Beacon + Project 3
# + Project 4 all live in it — see docs/BACKUP.md). Plain words: this makes one
# file that holds a copy of the whole database, so if the free Render database
# expires, the data can be restored into a new database.
#
# Usage (the connection string comes from YOUR environment, never from git):
#   DATABASE_URL='postgresql://user:pass@host:5432/beacon' bash scripts/backup-beacon-db.sh
#   BACKUP_DIR=/path/to/private/folder bash scripts/backup-beacon-db.sh
#
# Get the value from Render Dashboard -> beacon-db -> Connections ->
# "External Database URL". Never commit it, never paste it into chat/issues.
# This script never prints the URL or the password.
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
  exit 1
}

# Accept a JDBC-style URL too (jdbc:postgresql://...) by stripping the prefix.
URL="${DATABASE_URL#jdbc:}"

BACKUP_DIR="${BACKUP_DIR:-./backups}"
mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT="$BACKUP_DIR/beacon-db-$STAMP.dump"

echo "Backing up beacon-db -> $OUT"
# Custom format = compressed, restorable table-by-table with pg_restore.
# --no-owner/--no-privileges so it restores cleanly under a different user.
pg_dump --format=custom --no-owner --no-privileges --file="$OUT" "$URL"

# Prove the file is readable before calling it a backup.
if command -v pg_restore >/dev/null 2>&1; then
  TABLES="$(pg_restore --list "$OUT" | grep -c 'TABLE DATA' || true)"
  echo "Verified: archive readable, $TABLES table-data entries."
fi
if command -v sha256sum >/dev/null 2>&1; then
  sha256sum "$OUT" > "$OUT.sha256"
  echo "Checksum written: $OUT.sha256"
fi
ls -lh "$OUT"
echo "Done. Keep this file private (it contains all project data) and copy it"
echo "somewhere that is not this machine. Restore steps: docs/BACKUP.md"
