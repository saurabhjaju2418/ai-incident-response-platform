// Beacon alert-storm load test (k6). Local by default — see alert-storm.sh
// for the safety rules. Run:  k6 run scripts/alert-storm.k6.js
// Against a non-local target you must set CONFIRM_LIVE=1 explicitly.
import http from 'k6/http';
import { check } from 'k6';
import encoding from 'k6/encoding';

const BASE = __ENV.BEACON_BASE_URL || 'http://localhost:8080';
if (!BASE.startsWith('http://localhost') && !BASE.startsWith('http://127.0.0.1')
    && __ENV.CONFIRM_LIVE !== '1') {
  throw new Error(`Refusing non-local target ${BASE} without CONFIRM_LIVE=1`);
}
export const options = { vus: 5, iterations: 50 };
const auth = 'Basic ' + encoding.b64encode(
  `${__ENV.BEACON_USER || 'responder'}:${__ENV.BEACON_PASSWORD || 'demo-responder'}`);

export default function () {
  const res = http.post(`${BASE}/api/alerts`, JSON.stringify({
    title: 'k6 alert storm', source: 'k6',
    summary: `iteration ${__ITER}`, severity: 'HIGH',
    occurredAt: new Date().toISOString(),
    externalId: `k6-${__VU}-${__ITER}`,
  }), { headers: { 'Content-Type': 'application/json', Authorization: auth } });
  check(res, { 'alert accepted (202)': (r) => r.status === 202 });
}
