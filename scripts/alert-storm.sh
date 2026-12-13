#!/usr/bin/env bash
# Beacon alert-storm / dedup demo (Phase 4).
#
# Fires N copies of the same alert (varying externalId) plus a few distinct
# alerts, then shows that Beacon correlated the storm into ONE incident with
# N evidence items instead of N incidents.
#
# Safety: targets http://localhost:8080 by default. Pointing it anywhere else
# (e.g. the live Render demo) requires CONFIRM_LIVE=1, because a storm against
# a free-tier service is rude and slow. Keep N small on any shared instance.
#
# Usage:
#   bash scripts/alert-storm.sh [N]                 # local, default N=25
#   BEACON_BASE_URL=https://beacon-api-2vo2.onrender.com CONFIRM_LIVE=1 \
#     bash scripts/alert-storm.sh 10                # live demo, small storm
# Auth: BEACON_USER / BEACON_PASSWORD (default responder/demo-responder).
# If BEACON_WEBHOOK_TOKEN is set it is sent as X-Webhook-Token instead.
set -euo pipefail
BASE="${BEACON_BASE_URL:-http://localhost:8080}"
N="${1:-25}"
USER_NAME="${BEACON_USER:-responder}"
PASSWORD="${BEACON_PASSWORD:-demo-responder}"
case "$BASE" in
  http://localhost*|http://127.0.0.1*) ;;
  *) if [ "${CONFIRM_LIVE:-}" != "1" ]; then
       echo "Refusing non-local target $BASE without CONFIRM_LIVE=1" >&2; exit 2; fi ;;
esac
AUTH=(-u "$USER_NAME:$PASSWORD")
[ -n "${BEACON_WEBHOOK_TOKEN:-}" ] && AUTH=(-H "X-Webhook-Token: $BEACON_WEBHOOK_TOKEN")
RUN_ID="$(date +%s)"
echo "Storm: $N copies of one alert -> $BASE (run $RUN_ID)"
for i in $(seq 1 "$N"); do
  curl -s -o /dev/null -w "%{http_code} " "${AUTH[@]}" -X POST "$BASE/api/alerts" \
    -H 'Content-Type: application/json' \
    -d "{\"title\":\"Alert storm demo $RUN_ID\",\"source\":\"storm-script\",\"summary\":\"copy $i of $N\",\"severity\":\"HIGH\",\"occurredAt\":\"$(date -u +%Y-%m-%dT%H:%M:%SZ)\",\"externalId\":\"storm-$RUN_ID-$i\"}"
done
echo
echo "Replaying copy 1 with the same externalId (idempotency check)..."
curl -s -o /dev/null -w "%{http_code}\n" "${AUTH[@]}" -X POST "$BASE/api/alerts" \
  -H 'Content-Type: application/json' \
  -d "{\"title\":\"Alert storm demo $RUN_ID\",\"source\":\"storm-script\",\"summary\":\"copy 1 replay\",\"severity\":\"HIGH\",\"occurredAt\":\"$(date -u +%Y-%m-%dT%H:%M:%SZ)\",\"externalId\":\"storm-$RUN_ID-1\"}"
echo "Incidents now (look for ONE 'Alert storm demo $RUN_ID' with evidenceCount=$N):"
curl -s -u "$USER_NAME:$PASSWORD" "$BASE/api/incidents" | head -c 2000; echo
echo "Metrics summary:"
curl -s -u "$USER_NAME:$PASSWORD" "$BASE/api/observability/summary"; echo
