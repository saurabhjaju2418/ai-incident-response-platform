import { useEffect, useState } from 'react';
import { api, SAMPLE, setCredentials, clearCredentials, currentUser, API_BASE,
  type Incident, type IncidentDetail, type IncidentStatus, type Triage, type Citation, type AiStatus, type ObservabilitySummary } from './api';
import { LANGUAGES, initialLang, applyLang, initialTheme, applyTheme, t, type Lang, type Theme } from './i18n';
import GlassLoader from './GlassLoader';
import { GEM_THEMES, applyGem, initialGem } from './gem-themes';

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
  const [triage,setTriage] = useState<Triage|null>(null);
  const [aiStatus,setAiStatus] = useState<AiStatus|null>(null);
  const [rbQuery,setRbQuery] = useState(''); const [rbHits,setRbHits] = useState<Citation[]>([]);
  const [obs,setObs] = useState<ObservabilitySummary|null>(null);
  const [lang,setLang] = useState<Lang>(initialLang());
  const [theme,setTheme] = useState<Theme>(initialTheme());
  const [gem,setGem] = useState<string>(initialGem());
  const [busy,setBusy] = useState(false);
  useEffect(()=>{ applyLang(lang); },[lang]);
  useEffect(()=>{ applyTheme(theme); },[theme]);
  useEffect(()=>{ applyGem(gem); },[gem]);
  const pickers = (<div className="flex gap-2 flex-wrap">
    <label className="text-sm">🌐 <select aria-label={t(lang,'language')} className="bg-slate-800 border border-slate-600 rounded-lg px-2 py-2" value={lang} onChange={e=>setLang(e.target.value as Lang)}>{LANGUAGES.map(([c,n])=><option key={c} value={c}>{n}</option>)}</select></label>
    <label className="text-sm">🎨 <select aria-label={t(lang,'theme')} className="bg-slate-800 border border-slate-600 rounded-lg px-2 py-2" value={theme} onChange={e=>setTheme(e.target.value as Theme)}><option value="beacon">Beacon</option><option value="dark">Dark</option><option value="system">System</option><option value="day">Day</option></select></label>
    <label className="text-sm">💎 <select aria-label="Gem theme" className="bg-slate-800 border border-slate-600 rounded-lg px-2 py-2" value={gem} onChange={e=>setGem(e.target.value)}><option value="default">Default</option>{GEM_THEMES.map(g=><option key={g.id} value={g.id}>{g.name}</option>)}</select></label>
  </div>);

  async function load(){
    setBusy(true);
    try { setIncidents(await api.list()); setSampleMode(false); setError(''); }
    catch(e){ setIncidents(SAMPLE); setSampleMode(true);
      setError(`Backend unreachable at ${API_BASE} — showing labelled sample data. On Render's free tier the first request can take 30–60s while the service wakes; press Refresh. (${String(e).slice(0,120)})`); }
    finally { setBusy(false); }
  }
  useEffect(()=>{ if(user){ load(); api.aiStatus().then(setAiStatus).catch(()=>{});
    api.observability().then(setObs).catch(()=>{}); } },[user]);
  async function open(id:string){
    if(sampleMode){ setDetail(null); return; }
    try { setDetail(await api.detail(id));
      const hist = await api.triageHistory(id).catch(()=>[] as Triage[]);
      setTriage(hist[0] ?? null);
    } catch(e){ setError(String(e)); }
  }
  async function act(fn:()=>Promise<unknown>){
    if(busy) return; setBusy(true);
    try { await fn(); await load(); if(detail) setDetail(await api.detail(detail.incident.id)); }
    catch(e){ setError(String(e)); }
    finally { setBusy(false); }
  }
  if(!user) return (
    <main className="min-h-screen grid place-items-center p-4 sm:p-6"><div className="w-full max-w-3xl grid gap-6 justify-items-center">
      <div className="max-w-md w-full bg-slate-900 border border-slate-700 rounded-2xl p-8">
        <h1 className="text-3xl font-bold">🔦 Beacon</h1>
        <p className="text-slate-400 mt-2">AI Incident Response — ops console. {t(lang,'signIn')}</p><div className="mt-4">{pickers}</div>
        <div className="grid gap-3 mt-6">
          {DEMO_USERS.map(d=>(
            <button key={d.user} className="bg-amber-500 hover:bg-amber-400 text-black font-semibold rounded-lg py-3"
              onClick={()=>{ setCredentials(d.user,d.pass); setUser(d.user); }}>{d.label}</button>))}
        </div>
        <p className="text-xs text-slate-500 mt-4">Demo passwords are documented in the README and changeable via environment variables. Production uses OIDC/JWT (profile <code>oidc</code>).</p>
      </div>

      <section className="bg-slate-900 border border-slate-700 rounded-xl p-5 w-full max-w-3xl overflow-hidden">
        <h2 className="text-xl font-bold">MCP server (Phase 3)</h2>
        <p className="text-slate-400 text-sm mt-1">
          Beacon exposes incident tools to AI agents over MCP (Streamable HTTP).
          Endpoint: <code className="text-amber-300">{API_BASE}/mcp</code> — authentication required
          (demo Basic users, OIDC JWT, or a <code>BEACON_MCP_TOKEN</code> bearer service token).
          Read tools need VIEWER+, <code>propose_action</code>/<code>run_triage</code> need RESPONDER+ and only
          create PENDING proposals, <code>review_proposal</code> is ADMIN-only. No MCP tool executes actions;
          every call is rate-limited and audit-logged.
        </p>
        <ul className="grid sm:grid-cols-2 gap-2 mt-3 text-sm">
          {['list_incidents — incidents, newest first (read)',
            'get_incident — timeline, proposals, audit (read)',
            'search_runbooks — RAG hits with citations (read)',
            'get_triage — triage history (read)',
            'ai_status — provider or local fallback (read)',
            'run_triage — triage → PENDING proposals (responder+)',
            'propose_action — PENDING proposal only (responder+)',
            'review_proposal — approve/reject decision (admin)'].map(x=>(
            <li key={x} className="bg-slate-800 rounded-lg p-3"><code>{x.split(' — ')[0]}</code>
              <span className="text-slate-400"> — {x.split(' — ')[1]}</span></li>))}
        </ul>
        <p className="text-slate-400 text-sm mt-4">Example MCP client config (replace the placeholder token; never commit a real one):</p>
        <pre className="bg-slate-950 border border-slate-700 rounded-lg p-4 mt-2 text-xs overflow-x-auto">{JSON.stringify({
          mcpServers: { beacon: { url: `${API_BASE}/mcp`,
            headers: { Authorization: 'Bearer <BEACON_MCP_TOKEN>' } } }
        }, null, 2)}</pre>
      </section></div>
    </main>);
  return (
    <main className="max-w-6xl mx-auto p-4 sm:p-6">
      <header className="flex flex-wrap items-center gap-4 justify-between">
        <div><h1 className="text-3xl font-bold">🔦 Beacon — Incident Ops</h1>
        <p className="text-slate-400">{t(lang,'signedIn')} <b>{user}</b> · API: {API_BASE}</p></div>
        <div className="flex gap-2 flex-wrap items-center">{pickers}
          <button disabled={busy} className="bg-slate-800 border border-slate-600 rounded-lg px-4 py-2 disabled:opacity-50"
            onClick={()=>{ load(); api.observability().then(setObs).catch(()=>{}); }}>{busy?<><GlassLoader small label={t(lang,'loading')} /> {t(lang,'loading')}</>:t(lang,'refresh')}</button>
          <button disabled={busy} className="bg-amber-500 text-black font-semibold rounded-lg px-4 py-2 disabled:opacity-50"
            onClick={()=>act(()=>api.ingestDemo())}>{t(lang,'demoAlert')}</button>
          <button className="bg-slate-800 border border-slate-600 rounded-lg px-4 py-2"
            onClick={()=>{ clearCredentials(); setUser(''); setDetail(null); }}>{t(lang,'logout')}</button>
        </div>
      </header>
      {busy && <div className="mt-4"><GlassLoader tile label={t(lang,'loading')} /></div>}
      {sampleMode && <div className="mt-4 bg-yellow-900/40 border border-yellow-600 rounded-lg p-3">⚠️ {t(lang,'sample')}</div>}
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
          {incidents.length===0 && <p className="text-slate-400">{t(lang,'noIncidents')}</p>}
        </div>
        <div className="bg-slate-900 border border-slate-700 rounded-xl p-5 content-start">
          {!detail && <p className="text-slate-400">{t(lang,'select')}</p>}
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
            <h3 className="font-bold mt-6 mb-2">AI triage (Phase 2)</h3>
            {aiStatus && <p className="text-xs text-slate-400 mb-2">Provider: {aiStatus.provider} · embeddings: {aiStatus.embeddingMode}</p>}
            <button className="bg-violet-600 hover:bg-violet-500 font-semibold rounded-lg px-4 py-2 text-sm"
              onClick={()=>act(async()=>{ setTriage(await api.triage(detail.incident.id)); })}>
              {t(lang,'runTriage')}</button>
            {triage && <div className="bg-slate-800 rounded-lg p-4 text-sm mt-3 grid gap-2">
              <div><span className="px-2 py-0.5 rounded text-xs bg-violet-700">{triage.provider}</span>
                <span className="ml-2 text-slate-400">suggested severity <b>{triage.suggestedSeverity}</b></span></div>
              <p><b>Summary:</b> {triage.summary}</p>
              <p><b>Probable cause:</b> {triage.probableCause}</p>
              <div><b>Suggested actions</b> (added below as proposals — admin approve/reject):
                <ul className="list-disc ml-5">{triage.suggestedActions.map((a,i)=><li key={i}>{a}</li>)}</ul></div>
              <div><b>Runbook citations:</b>
                <ul className="grid gap-1 mt-1">{triage.citations.map((c,i)=>(
                  <li key={i} className="text-slate-300">📖 {c.runbookTitle} / {c.section} (score {c.score})<br/>
                  <span className="text-slate-400">{c.excerpt}</span></li>))}</ul></div>
            </div>}
            <h3 className="font-bold mt-6 mb-2">Response proposals (human approval — never auto-executed)</h3>
            <ul className="grid gap-2">{detail.proposals.map(p=>(
              <li key={p.id} className="bg-slate-800 rounded-lg p-3 text-sm">
                <b>{p.action}</b> — {p.approvalState}<br/><span className="text-slate-400">{p.rationale}</span>
                {p.reviewedBy && <><br/><span className="text-slate-400">Reviewed by {p.reviewedBy}</span></>}
                {p.approvalState==='PENDING' && <div className="flex gap-2 mt-2">
                  <button className="bg-green-600 rounded px-3 py-1" onClick={()=>act(()=>api.review(p.id,true))}>{t(lang,'approve')}</button>
                  <button className="bg-red-700 rounded px-3 py-1" onClick={()=>act(()=>api.review(p.id,false))}>{t(lang,'reject')}</button>
                </div>}
              </li>))}
            </ul>
            <div className="grid gap-2 mt-4">
              <input className="bg-slate-800 border border-slate-600 rounded-lg p-2" aria-label={t(lang,'actionPh')} placeholder={t(lang,'actionPh')}
                value={action} onChange={e=>setAction(e.target.value)} />
              <input className="bg-slate-800 border border-slate-600 rounded-lg p-2" aria-label={t(lang,'whyPh')} placeholder={t(lang,'whyPh')}
                value={rationale} onChange={e=>setRationale(e.target.value)} />
              <button className="bg-amber-500 text-black font-semibold rounded-lg py-2"
                onClick={()=>{ if(!action.trim()||!rationale.trim()){ setError(t(lang,'fillBoth')); return; } act(async()=>{ await api.propose(detail.incident.id,action,rationale); setAction(''); setRationale(''); }); }}>
                {t(lang,'propose')}</button>
            </div>
            <h3 className="font-bold mt-6 mb-2">Audit log</h3>
            <ul className="grid gap-1 text-sm text-slate-300">{detail.audit.map(a=>(
              <li key={a.id}>{new Date(a.createdAt).toLocaleString()} · <b>{a.actor}</b> · {a.action} — {a.detail}</li>))}
            </ul>
          </>}
        </div>
      </section>
      <section className="bg-slate-900 border border-slate-700 rounded-xl p-5 mt-6">
        <h2 className="text-xl font-bold">Status &amp; observability (v1.0)</h2>
        {obs ? <>
          <p className="text-slate-400 text-sm mt-1">
            Beacon v{obs.version} · AI provider: <b>{obs.provider}</b> · embeddings: {obs.embeddingMode}.
            Full Prometheus metrics at <code className="text-amber-300">{API_BASE}/actuator/prometheus</code> (ADMIN-only);
            health is public. Grafana dashboard ships in the repo (<code>docs/grafana/</code>) for local use — not hosted here.
          </p>
          <ul className="grid sm:grid-cols-3 gap-2 mt-3 text-sm">
            {Object.entries(obs.counters).map(([k,v])=>(
              <li key={k} className="bg-slate-800 rounded-lg p-3">
                <div className="text-2xl font-bold">{v}</div>
                <code className="text-slate-400 text-xs">{k}</code></li>))}
          </ul>
        </> : <p className="text-slate-400 text-sm mt-1">Metrics summary unavailable (backend waking up?) — press Refresh.</p>}
      </section>
      <section className="bg-slate-900 border border-slate-700 rounded-xl p-5 mt-6">
        <h2 className="text-xl font-bold">Runbook search (RAG corpus)</h2>
        <p className="text-slate-400 text-sm mt-1">Search seeded runbooks by similarity. Hits show runbook + section citations.</p>
        <div className="flex gap-2 mt-3">
          <input className="flex-1 bg-slate-800 border border-slate-600 rounded-lg p-2"
            aria-label={t(lang,'search')} placeholder="e.g. checkout latency p95" value={rbQuery} onChange={e=>setRbQuery(e.target.value)} />
          <button className="bg-amber-500 text-black font-semibold rounded-lg px-4 py-2"
            onClick={()=>{ if(!rbQuery.trim()){ setError(t(lang,'enterQuery')); return; } act(async()=>{ setRbHits(await api.runbookSearch(rbQuery)); }); }}>{t(lang,'search')}</button>
        </div>
        <ul className="grid gap-2 mt-3">{rbHits.map((c,i)=>(
          <li key={i} className="bg-slate-800 rounded-lg p-3 text-sm">
            📖 <b>{c.runbookTitle}</b> / {c.section} (score {c.score})<br/>
            <span className="text-slate-400">{c.excerpt}</span></li>))}</ul>
      </section>

      <section className="bg-slate-900 border border-slate-700 rounded-xl p-5 mt-6">
        <h2 className="text-xl font-bold">MCP server (Phase 3)</h2>
        <p className="text-slate-400 text-sm mt-1">
          Beacon exposes incident tools to AI agents over MCP (Streamable HTTP).
          Endpoint: <code className="text-amber-300">{API_BASE}/mcp</code> — authentication required
          (demo Basic users, OIDC JWT, or a <code>BEACON_MCP_TOKEN</code> bearer service token).
          Read tools need VIEWER+, <code>propose_action</code>/<code>run_triage</code> need RESPONDER+ and only
          create PENDING proposals, <code>review_proposal</code> is ADMIN-only. No MCP tool executes actions;
          every call is rate-limited and audit-logged.
        </p>
        <ul className="grid sm:grid-cols-2 gap-2 mt-3 text-sm">
          {['list_incidents — incidents, newest first (read)',
            'get_incident — timeline, proposals, audit (read)',
            'search_runbooks — RAG hits with citations (read)',
            'get_triage — triage history (read)',
            'ai_status — provider or local fallback (read)',
            'run_triage — triage → PENDING proposals (responder+)',
            'propose_action — PENDING proposal only (responder+)',
            'review_proposal — approve/reject decision (admin)'].map(x=>(
            <li key={x} className="bg-slate-800 rounded-lg p-3"><code>{x.split(' — ')[0]}</code>
              <span className="text-slate-400"> — {x.split(' — ')[1]}</span></li>))}
        </ul>
        <p className="text-slate-400 text-sm mt-4">Example MCP client config (replace the placeholder token; never commit a real one):</p>
        <pre className="bg-slate-950 border border-slate-700 rounded-lg p-4 mt-2 text-xs overflow-x-auto">{JSON.stringify({
          mcpServers: { beacon: { url: `${API_BASE}/mcp`,
            headers: { Authorization: 'Bearer <BEACON_MCP_TOKEN>' } } }
        }, null, 2)}</pre>
      </section>
    </main>);
}
