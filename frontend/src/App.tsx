import { useEffect, useState } from 'react';
import { api, SAMPLE, setCredentials, currentUser, API_BASE,
  type Incident, type IncidentDetail, type IncidentStatus } from './api';

const sevColor: Record<string,string> = { CRITICAL:'bg-red-600', HIGH:'bg-orange-500', MEDIUM:'bg-yellow-500 text-black', LOW:'bg-sky-600' };
const DEMO_USERS = [
  { user:'admin', pass:'demo-admin', label:'Admin (can approve)' },
  { user:'responder', pass:'demo-responder', label:'Responder' },
  { user:'viewer', pass:'demo-viewer', label:'Viewer (read-only)' },
];
export default function App(){
  const [user,setUser] = useState(currentUser());
  const [incidents,setIncidents] = useState<Incident[]>([]);
  const [detail,setDetail] = useState<IncidentDetail|null>(null);
  const [sampleMode,setSampleMode] = useState(false);
  const [error,setError] = useState('');
  const [action,setAction] = useState(''); const [rationale,setRationale] = useState('');

  async function load(){
    try { setIncidents(await api.list()); setSampleMode(false); setError(''); }
    catch(e){ setIncidents(SAMPLE); setSampleMode(true);
      setError(`Backend unreachable at ${API_BASE} — showing labelled sample data. On Render's free tier the first request can take 30–60s while the service wakes; press Refresh. (${String(e).slice(0,120)})`); }
  }
  useEffect(()=>{ if(user) load(); },[user]);
  async function open(id:string){
    if(sampleMode){ setDetail(null); return; }
    try { setDetail(await api.detail(id)); } catch(e){ setError(String(e)); }
  }
  async function act(fn:()=>Promise<unknown>){
    try { await fn(); await load(); if(detail) setDetail(await api.detail(detail.incident.id)); }
    catch(e){ setError(String(e)); }
  }
  if(!user) return (
    <main className="min-h-screen grid place-items-center p-6">
      <div className="max-w-md w-full bg-slate-900 border border-slate-700 rounded-2xl p-8">
        <h1 className="text-3xl font-bold">🔦 Beacon</h1>
        <p className="text-slate-400 mt-2">AI Incident Response — ops console. Sign in with a demo role:</p>
        <div className="grid gap-3 mt-6">
          {DEMO_USERS.map(d=>(
            <button key={d.user} className="bg-amber-500 hover:bg-amber-400 text-black font-semibold rounded-lg py-3"
              onClick={()=>{ setCredentials(d.user,d.pass); setUser(d.user); }}>{d.label}</button>))}
        </div>
        <p className="text-xs text-slate-500 mt-4">Demo passwords are documented in the README and changeable via environment variables. Production uses OIDC/JWT (profile <code>oidc</code>).</p>
      </div>
    </main>);
  return (
    <main className="max-w-6xl mx-auto p-6">
      <header className="flex flex-wrap items-center gap-4 justify-between">
        <div><h1 className="text-3xl font-bold">🔦 Beacon — Incident Ops</h1>
        <p className="text-slate-400">Signed in as <b>{user}</b> · API: {API_BASE}</p></div>
        <div className="flex gap-2">
          <button className="bg-slate-800 border border-slate-600 rounded-lg px-4 py-2" onClick={load}>Refresh</button>
          <button className="bg-amber-500 text-black font-semibold rounded-lg px-4 py-2"
            onClick={()=>act(()=>api.ingestDemo())}>Send demo alert</button>
        </div>
      </header>
      {sampleMode && <div className="mt-4 bg-yellow-900/40 border border-yellow-600 rounded-lg p-3">⚠️ Sample data mode — not live.</div>}
      {error && <div className="mt-4 bg-red-900/40 border border-red-600 rounded-lg p-3 text-sm">{error}</div>}
      <section className="grid md:grid-cols-2 gap-6 mt-6">
        <div className="grid gap-3 content-start">
          {incidents.map(i=>(
            <button key={i.id} onClick={()=>open(i.id)}
              className="text-left bg-slate-900 border border-slate-700 hover:border-amber-500 rounded-xl p-4">
              <div className="flex gap-2 items-center flex-wrap">
                <span className={`px-2 py-0.5 rounded text-xs font-bold ${sevColor[i.severity]}`}>{i.severity}</span>
                <span className="px-2 py-0.5 rounded text-xs bg-slate-700">{i.status}</span>
                <span className="text-xs text-slate-400">{i.source} · {i.evidenceCount} evidence</span>
              </div>
              <div className="font-semibold mt-2">{i.title}</div>
              <div className="text-xs text-slate-400">Opened {new Date(i.openedAt).toLocaleString()}</div>
            </button>))}
          {incidents.length===0 && <p className="text-slate-400">No incidents yet. Send a demo alert.</p>}
        </div>
        <div className="bg-slate-900 border border-slate-700 rounded-xl p-5 content-start">
          {!detail && <p className="text-slate-400">Select an incident to see its evidence timeline, proposals and audit log.</p>}
          {detail && <>
            <h2 className="text-xl font-bold">{detail.incident.title}</h2>
            <div className="flex gap-2 mt-3 flex-wrap">
              {(['OPEN','ACKNOWLEDGED','RESOLVED'] as IncidentStatus[]).map(s=>(
                <button key={s} className="bg-slate-800 border border-slate-600 rounded-lg px-3 py-1.5 text-sm"
                  onClick={()=>act(()=>api.setStatus(detail.incident.id,s))}>{s}</button>))}
            </div>
            <h3 className="font-bold mt-6 mb-2">Evidence timeline</h3>
            <ul className="grid gap-2">{detail.evidence.map(e=>(
              <li key={e.id} className="bg-slate-800 rounded-lg p-3 text-sm">
                <span className="text-slate-400">{new Date(e.observedAt).toLocaleString()} · {e.source}</span><br/>{e.summary}</li>))}
            </ul>
            <h3 className="font-bold mt-6 mb-2">Response proposals (human approval — never auto-executed)</h3>
            <ul className="grid gap-2">{detail.proposals.map(p=>(
              <li key={p.id} className="bg-slate-800 rounded-lg p-3 text-sm">
                <b>{p.action}</b> — {p.approvalState}<br/><span className="text-slate-400">{p.rationale}</span>
                {p.reviewedBy && <><br/><span className="text-slate-400">Reviewed by {p.reviewedBy}</span></>}
                {p.approvalState==='PENDING' && <div className="flex gap-2 mt-2">
                  <button className="bg-green-600 rounded px-3 py-1" onClick={()=>act(()=>api.review(p.id,true))}>Approve (admin)</button>
                  <button className="bg-red-700 rounded px-3 py-1" onClick={()=>act(()=>api.review(p.id,false))}>Reject</button>
                </div>}
              </li>))}
            </ul>
            <div className="grid gap-2 mt-4">
              <input className="bg-slate-800 border border-slate-600 rounded-lg p-2" placeholder="Proposed action"
                value={action} onChange={e=>setAction(e.target.value)} />
              <input className="bg-slate-800 border border-slate-600 rounded-lg p-2" placeholder="Why is this safe?"
                value={rationale} onChange={e=>setRationale(e.target.value)} />
              <button className="bg-amber-500 text-black font-semibold rounded-lg py-2"
                onClick={()=>act(async()=>{ await api.propose(detail.incident.id,action,rationale); setAction(''); setRationale(''); })}>
                Propose action</button>
            </div>
            <h3 className="font-bold mt-6 mb-2">Audit log</h3>
            <ul className="grid gap-1 text-sm text-slate-300">{detail.audit.map(a=>(
              <li key={a.id}>{new Date(a.createdAt).toLocaleString()} · <b>{a.actor}</b> · {a.action} — {a.detail}</li>))}
            </ul>
          </>}
        </div>
      </section>
    </main>);
}
