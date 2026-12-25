import { useEffect, useRef, useState } from 'react';
import { api, SAMPLE, setCredentials, clearCredentials, currentUser, API_BASE,
  type Incident, type IncidentDetail, type IncidentStatus, type Triage, type Citation, type AiStatus, type ObservabilitySummary } from './api';
import { LANGUAGES, initialLang, applyLang, initialTheme, applyTheme, t, type Lang, type Theme } from './i18n';
import GlassLoader from './GlassLoader';
import HelpSection from './HelpSection';
import { GEM_THEMES, applyGem, initialGem } from './gem-themes';

const sevColor: Record<string,string> = { CRITICAL:'bg-red-600 text-white', HIGH:'bg-orange-500 text-black', MEDIUM:'bg-yellow-500 text-black', LOW:'bg-sky-600 text-black' };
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
  const [rbSearched,setRbSearched] = useState(false);
  const listScrollY = useRef(0); // Tip 4: restore list scroll on Back
  const [notice,setNotice] = useState(''); const [noticeSeq,setNoticeSeq] = useState(0); const [opening,setOpening] = useState('');
  const [updatedAt,setUpdatedAt] = useState(''); const [searchedQuery,setSearchedQuery] = useState('');
  const [confirmReject,setConfirmReject] = useState('');
  const sessionSeq = useRef(0); const openSeq = useRef(0); // stale-response guards (logout / rapid incident switching)
  useEffect(()=>{ applyLang(lang); },[lang]);
  useEffect(()=>{ applyTheme(theme); },[theme]);
  useEffect(()=>{ applyGem(gem); },[gem]);
  useEffect(()=>{ if(theme!=='system') return; const mq=matchMedia('(prefers-color-scheme: dark)');
    const on=()=>applyTheme('system'); mq.addEventListener?.('change',on); return ()=>mq.removeEventListener?.('change',on); },[theme]);
  const pickers = (<details className="picker-disclosure"><summary aria-label={t(lang,'display')}>🌐 🎨 💎 {t(lang,'display')}</summary><div className="flex gap-2 flex-wrap mt-2">
    <label className="field-label text-sm" htmlFor="beacon-lang">🌐 {t(lang,'language')}<select id="beacon-lang" aria-label={t(lang,'language')} className="bg-slate-800 border border-slate-600 rounded-lg px-2 py-2" value={lang} onChange={e=>setLang(e.target.value as Lang)}>{LANGUAGES.map(([c,n])=><option key={c} value={c}>{n}</option>)}</select></label>
    <label className="field-label text-sm" htmlFor="beacon-theme">🎨 {t(lang,'theme')}<select id="beacon-theme" aria-label={t(lang,'theme')} className="bg-slate-800 border border-slate-600 rounded-lg px-2 py-2" value={theme} onChange={e=>setTheme(e.target.value as Theme)}><option value="beacon">Beacon</option><option value="dark">Dark</option><option value="system">System</option><option value="day">Day</option></select></label>
    <label className="field-label text-sm" htmlFor="beacon-gem"><span><span className="gem-swatch" aria-hidden="true" style={{background:`linear-gradient(135deg, ${GEM_THEMES.find(g=>g.id===gem)?.accent2 ?? '#fbbf24'}, ${GEM_THEMES.find(g=>g.id===gem)?.accent ?? '#f59e0b'})`}}/>💎 {t(lang,'gemTheme')}</span><select id="beacon-gem" aria-label={t(lang,'gemTheme')} className="bg-slate-800 border border-slate-600 rounded-lg px-2 py-2" value={gem} onChange={e=>setGem(e.target.value)}><option value="default">Default</option>{GEM_THEMES.map(g=><option key={g.id} value={g.id}>{g.name}</option>)}</select></label>
  </div></details>);

  async function load(keepBusy=false){
    const seq=sessionSeq.current;
    if(!keepBusy) setBusy(true);
    try { const list=await api.list(); if(seq!==sessionSeq.current) return;
      setIncidents(list); setSampleMode(false); setError(''); setUpdatedAt(new Date().toLocaleTimeString(lang)); }
    catch(e){ if(seq!==sessionSeq.current) return;
      const msg=String(e);
      if(/\b40[13]\b/.test(msg)){ // signed in but rejected: NOT a cold start, sample data would mislead
        setIncidents([]); setSampleMode(false); setDetail(null); setTriage(null);
        setError(`Sign-in was rejected (${msg.slice(0,120)}). Log out and sign in again with a demo role; if demo passwords were changed on the server, the one-click demo buttons will not work.`);
      } else { setIncidents(SAMPLE); setSampleMode(true); setDetail(null); setTriage(null);
        setError(`Backend unreachable at ${API_BASE} — showing labelled sample data. On Render's free tier the first request can take 2-3 minutes while the service wakes; press Refresh. (${msg.slice(0,120)})`); } }
    finally { if(!keepBusy && seq===sessionSeq.current) setBusy(false); }
  }
  function refreshSide(){ api.aiStatus().then(setAiStatus).catch(()=>{});
    api.observability().then(setObs).catch(()=>{}); }
  useEffect(()=>{ if(user){ load(); refreshSide(); } },[user]);
  async function open(id:string){
    if(sampleMode){ setDetail(null); return; }
    const seq=++openSeq.current; const sess=sessionSeq.current;
    listScrollY.current = window.scrollY; // Tip 4: remember list position
    setOpening(id); setTriage(null); setAction(''); setRationale(''); setConfirmReject('');
    setError(''); setNotice('');
    try { const d=await api.detail(id);
      if(seq!==openSeq.current||sess!==sessionSeq.current) return; // a newer open/logout won
      setDetail(d);
      const hist = await api.triageHistory(id).catch(()=>[] as Triage[]);
      if(seq!==openSeq.current||sess!==sessionSeq.current) return;
      setTriage(hist[0] ?? null);
    } catch(e){ if(seq===openSeq.current&&sess===sessionSeq.current)
      setError(`${String(e)} — ${t(lang,'errorFix')}`); }
    finally { if(seq===openSeq.current) setOpening(''); }
  }
  async function act(fn:()=>Promise<unknown>, opts:{reload?:boolean}={}){
    if(busy) return; setBusy(true); setError(''); setNotice('');
    const sess=sessionSeq.current;
    try { await fn(); if(sess!==sessionSeq.current) return;
      setNotice(t(lang,'done')); setNoticeSeq(s=>s+1);
      if(opts.reload!==false){ await load(true); refreshSide();
        if(detail && sess===sessionSeq.current){
          try { setDetail(await api.detail(detail.incident.id)); }
          catch { setError('Action finished, but refreshing the incident detail failed — press Refresh before retrying, so you do not submit it twice.'); } } }
    } catch(e){ if(sess===sessionSeq.current) setError(`${String(e)} — ${t(lang,'errorFix')}`); }
    finally { if(sess===sessionSeq.current) setBusy(false); }
  }
  function logout(){ sessionSeq.current++; openSeq.current++; clearCredentials();
    setUser(''); setIncidents([]); setDetail(null); setTriage(null); setAiStatus(null);
    setObs(null); setError(''); setNotice(''); setSampleMode(false); setAction('');
    setRationale(''); setRbQuery(''); setRbHits([]); setRbSearched(false);
    setSearchedQuery(''); setBusy(false); setOpening(''); setUpdatedAt(''); setConfirmReject(''); }
  function runSearch(){ const q=rbQuery.trim(); if(!q) return;
    act(async()=>{ try { setRbHits(await api.runbookSearch(q)); }
      catch(e){ setRbHits([]); throw e; }
      setRbSearched(true); setSearchedQuery(q); }, {reload:false}); }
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

      <HelpSection lang={lang} />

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
        <p className="text-slate-400">{t(lang,'signedIn')} <b>{user}</b> · API: {API_BASE}{updatedAt?` · updated ${updatedAt}`:''}</p></div>
        <div className="flex gap-2 flex-wrap items-center">{pickers}
          <button disabled={busy} title={busy?t(lang,'busyReason'):undefined} aria-describedby={busy?'busy-reason':undefined} className="bg-slate-800 border border-slate-600 rounded-lg px-4 py-2 disabled:opacity-50"
            onClick={async()=>{ await load(); refreshSide(); if(detail&&!sampleMode) open(detail.incident.id); }}>{busy?<><GlassLoader small label={t(lang,'loading')} /> {t(lang,'loading')}</>:t(lang,'refresh')}</button>
          <button disabled={busy||user==='viewer'||sampleMode} title={user==='viewer'?t(lang,'responderOnly'):sampleMode?t(lang,'sampleReason'):busy?t(lang,'busyReason'):undefined} aria-describedby={user==='viewer'?'demo-reason':sampleMode?'sample-reason':busy?'busy-reason':undefined} className="primary-action bg-amber-500 text-black font-semibold rounded-lg px-4 py-2 disabled:opacity-50"
            onClick={()=>act(()=>api.ingestDemo())}>{t(lang,'demoAlert')}</button>
          <button className="bg-slate-800 border border-slate-600 rounded-lg px-4 py-2"
            onClick={logout}>{t(lang,'logout')}</button>
        </div>
      </header>
      {busy && <p id="busy-reason" className="text-xs text-slate-400 mt-2">{t(lang,'busyReason')}</p>}
      {user==='viewer' && <p id="demo-reason" className="text-xs text-slate-400 mt-2">{t(lang,'responderOnly')}</p>}
      {busy && <div className="mt-4" aria-busy="true"><GlassLoader tile label={t(lang,'loading')} />
        <div className="skeleton-grid" aria-hidden="true"><div className="skeleton"/><div className="skeleton"/><div className="skeleton"/></div></div>}
      {notice && !busy && <div key={noticeSeq} role="status" aria-live="polite" className="pulse-confirm mt-4 bg-green-900/40 border border-green-600 rounded-lg p-3">{notice}</div>}
      {sampleMode && <div className="mt-4 bg-yellow-900/40 border border-yellow-600 rounded-lg p-3">⚠️ {t(lang,'sample')}</div>}
      {error && <div role="alert" className="mt-4 bg-red-900/40 border border-red-600 rounded-lg p-3 text-sm">{error}</div>}
      <HelpSection lang={lang} />
      <section className="grid md:grid-cols-2 gap-6 mt-6">
        <div className="grid gap-3 content-start">
          {incidents.map(i=>(
            <button key={i.id} onClick={()=>open(i.id)} disabled={sampleMode} title={sampleMode?t(lang,'sampleReason'):undefined} aria-describedby={sampleMode?'sample-reason':undefined} aria-expanded={detail?.incident.id===i.id} aria-current={detail?.incident.id===i.id||undefined}
              className={`incident-card text-left bg-slate-900 border hover:border-amber-500 rounded-xl p-4 ${detail?.incident.id===i.id?'is-expanded border-amber-500':'border-slate-700'} ${opening===i.id?'is-opening':''}`}>
              <div className="flex gap-2 items-center flex-wrap">
                <span className={`px-2 py-0.5 rounded text-xs font-bold ${sevColor[i.severity]??'bg-slate-600 text-white'}`}>{i.severity}</span>
                <span className="px-2 py-0.5 rounded text-xs bg-slate-700">{i.status}</span>
                <span className="text-xs text-slate-400">{i.source} · {i.evidenceCount} evidence</span>
                {detail?.incident.id===i.id && <span className="px-2 py-0.5 rounded text-xs font-bold bg-amber-500 text-black">✓ {t(lang,'selected')}</span>}
              </div>
              <div className="font-semibold mt-2">{i.title}</div>
              <div className="text-xs text-slate-400">Opened {new Date(i.openedAt).toLocaleString(lang)}</div>
            </button>))}
          {sampleMode && <p id="sample-reason" className="text-xs text-slate-400">{t(lang,'sampleReason')}</p>}
          {incidents.length===0 && !busy && <div className="bg-slate-900 border border-slate-700 rounded-xl p-4"><p className="text-slate-400">{t(lang,'noIncidents')}</p>
            <button disabled={busy||user==='viewer'||sampleMode} title={user==='viewer'?t(lang,'responderOnly'):sampleMode?t(lang,'sampleReason'):busy?t(lang,'busyReason'):undefined} className="primary-action bg-amber-500 text-black font-semibold rounded-lg px-4 py-2 mt-3 disabled:opacity-50" onClick={()=>act(()=>api.ingestDemo())}>{t(lang,'demoAlert')}</button>
            {user==='viewer' && <p className="text-xs text-slate-400 mt-2">{t(lang,'responderOnly')}</p>}</div>}
        </div>
        <div key={detail?.incident.id??'empty'} className={`detail-panel bg-slate-900 border rounded-xl p-5 content-start ${detail?'border-amber-500 stage-focus':'border-slate-700'}`} aria-busy={!!opening}>
          {opening && <div className="skeleton" aria-hidden="true"/>}
          {!detail && !opening && <p className="text-slate-400">{t(lang,'select')}</p>}
          {detail && <>
            <button className="bg-slate-800 border border-slate-600 rounded-lg px-3 py-1.5 text-sm mb-3"
              onClick={()=>{ setDetail(null); requestAnimationFrame(()=>window.scrollTo({top:listScrollY.current})); }}>← {t(lang,'back')}</button>
            <h2 className="text-xl font-bold">{detail.incident.title}</h2>
            {(()=>{ const steps=[{label:t(lang,'stepTriage'),done:!!triage},{label:t(lang,'stepProposal'),done:detail.proposals.length>0},{label:t(lang,'stepApprove'),done:detail.proposals.some(p=>p.approvalState!=='PENDING')}];
              const cur=steps.findIndex(x=>!x.done); return (
              <ol className="stepper" aria-label={t(lang,'progress')}>{steps.map((st,idx)=>(
                <li key={st.label} aria-current={idx===cur?'step':undefined} className={st.done?'is-done':idx===cur?'is-current':''}>
                  <span aria-hidden="true">{st.done?'✓':idx+1}</span> {st.label}</li>))}</ol>); })()}
            <div className="flex gap-2 mt-3 flex-wrap">
              {(['OPEN','ACKNOWLEDGED','RESOLVED'] as IncidentStatus[]).map(s=>(
                <button key={s} aria-pressed={detail.incident.status===s}
                  disabled={busy||user==='viewer'||sampleMode||detail.incident.status===s}
                  title={user==='viewer'?t(lang,'responderOnly'):detail.incident.status===s?'Current status':busy?t(lang,'busyReason'):undefined}
                  aria-describedby={user==='viewer'?'status-reason':busy?'busy-reason':undefined}
                  className={`border rounded-lg px-3 py-1.5 text-sm disabled:opacity-60 ${detail.incident.status===s?'bg-amber-500 text-black font-bold border-amber-500':'bg-slate-800 border-slate-600'}`}
                  onClick={()=>act(()=>api.setStatus(detail.incident.id,s))}>{detail.incident.status===s?'✓ ':''}{s}</button>))}
            </div>
            {user==='viewer' && <p id="status-reason" className="text-xs text-slate-400 mt-1">{t(lang,'responderOnly')}</p>}
            <h3 className="font-bold mt-6 mb-2">Evidence timeline</h3>
            {detail.evidence.length===0 && <p className="text-slate-400 text-sm">{t(lang,'noEvidence')}</p>}
            <ul className="grid gap-2">{detail.evidence.map(e=>(
              <li key={e.id} className="bg-slate-800 rounded-lg p-3 text-sm">
                <span className="text-slate-400">{new Date(e.observedAt).toLocaleString(lang)} · {e.source}</span><br/>{e.summary}</li>))}
            </ul>
            <h3 className="font-bold mt-6 mb-2">AI triage (Phase 2)</h3>
            {aiStatus && <p className="text-xs text-slate-400 mb-2">Provider: {aiStatus.provider}{/local|fallback/i.test(aiStatus.provider)?' — local fallback (no external AI key configured)':''} · embeddings: {aiStatus.embeddingMode}</p>}
            <button disabled={busy||user==='viewer'||sampleMode} title={user==='viewer'?t(lang,'responderOnly'):sampleMode?t(lang,'sampleReason'):busy?t(lang,'busyReason'):undefined} aria-describedby={user==='viewer'?'triage-reason':busy?'busy-reason':undefined} className="primary-action bg-violet-600 hover:bg-violet-500 font-semibold rounded-lg px-4 py-2 text-sm disabled:opacity-50"
              onClick={()=>act(async()=>{ setTriage(await api.triage(detail.incident.id)); })}>
              {t(lang,'runTriage')}</button>
            {user==='viewer' && <p id="triage-reason" className="text-xs text-slate-400 mt-1">{t(lang,'responderOnly')}</p>}
            {!triage && <p className="text-slate-400 text-sm mt-2">{t(lang,'triageHint')}</p>}
            {triage && <div className="mask-reveal bg-slate-800 rounded-lg p-4 text-sm mt-3 grid gap-2">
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
            {detail.proposals.length===0 && <p className="text-slate-400 text-sm">{t(lang,'noProposals')}</p>}
            <ul className="grid gap-2">{detail.proposals.map(p=>(
              <li key={p.id} className="bg-slate-800 rounded-lg p-3 text-sm">
                <b>{p.action}</b> — {p.approvalState}<br/><span className="text-slate-400">{p.rationale}</span>
                {p.reviewedBy && <><br/><span className="text-slate-400">Reviewed by {p.reviewedBy}</span></>}
                {p.approvalState==='PENDING' && <div className="flex gap-2 mt-2 items-center">
                  <button disabled={busy||user!=='admin'||sampleMode} title={user!=='admin'?t(lang,'adminOnly'):sampleMode?t(lang,'sampleReason'):busy?t(lang,'busyReason'):undefined} aria-describedby={user!=='admin'?`admin-reason-${p.id}`:busy?'busy-reason':undefined} className="primary-action bg-green-700 text-white rounded px-3 py-1 disabled:opacity-50" onClick={()=>act(()=>api.review(p.id,true))}>{t(lang,'approve')}</button>
                  {confirmReject===p.id
                    ? <><span className="text-xs text-red-300">Reject for good?</span>
                      <button disabled={busy} className="destructive-action border border-red-500 bg-red-900/40 text-red-200 rounded px-3 py-1 disabled:opacity-50" onClick={()=>{ setConfirmReject(''); act(()=>api.review(p.id,false)); }}>Yes, reject</button>
                      <button disabled={busy} className="border border-slate-600 rounded px-3 py-1 disabled:opacity-50" onClick={()=>setConfirmReject('')}>Keep</button></>
                    : <button disabled={busy||user!=='admin'||sampleMode} title={user!=='admin'?t(lang,'adminOnly'):busy?t(lang,'busyReason'):undefined} aria-describedby={user!=='admin'?`admin-reason-${p.id}`:busy?'busy-reason':undefined} className="destructive-action border border-red-500 text-red-300 rounded px-3 py-1 disabled:opacity-50" onClick={()=>setConfirmReject(p.id)}>⚠ {t(lang,'reject')}</button>}
                </div>}
                {p.approvalState==='PENDING' && user!=='admin' && <p id={`admin-reason-${p.id}`} className="text-xs text-slate-400 mt-1">{t(lang,'adminOnly')}</p>}
              </li>))}
            </ul>
            <div className="grid gap-2 mt-4">
              <label className="field-label text-sm" htmlFor="propose-action">{t(lang,'actionPh')}
              <input id="propose-action" maxLength={240} className="bg-slate-800 border border-slate-600 rounded-lg p-2" placeholder={t(lang,'actionPh')}
                value={action} onChange={e=>setAction(e.target.value)} /></label>
              <label className="field-label text-sm" htmlFor="propose-why">{t(lang,'whyPh')}
              <input id="propose-why" maxLength={1000} className="bg-slate-800 border border-slate-600 rounded-lg p-2" placeholder={t(lang,'whyPh')}
                value={rationale} onChange={e=>setRationale(e.target.value)}
                onKeyDown={e=>{ if(e.key==='Enter'&&action.trim()&&rationale.trim()&&user!=='viewer'&&!busy&&!sampleMode)
                  act(async()=>{ await api.propose(detail.incident.id,action.trim(),rationale.trim()); setAction(''); setRationale(''); }); }} /></label>
              <button disabled={busy||user==='viewer'||sampleMode||!action.trim()||!rationale.trim()}
                title={user==='viewer'?t(lang,'responderOnly'):(!action.trim()||!rationale.trim())?t(lang,'fillBoth'):busy?t(lang,'busyReason'):undefined}
                aria-describedby="propose-reason" className="primary-action bg-amber-500 text-black font-semibold rounded-lg py-2 disabled:opacity-50"
                onClick={()=>act(async()=>{ await api.propose(detail.incident.id,action.trim(),rationale.trim()); setAction(''); setRationale(''); })}>
                {t(lang,'propose')}</button>
              <p id="propose-reason" className="text-xs text-slate-400">{user==='viewer'?t(lang,'responderOnly'):(!action.trim()||!rationale.trim())?t(lang,'fillBoth'):''}</p>
            </div>
            <h3 className="font-bold mt-6 mb-2">Audit log</h3>
            {detail.audit.length===0 && <p className="text-slate-400 text-sm">{t(lang,'noAudit')}</p>}
            <ul className="grid gap-1 text-sm text-slate-300">{detail.audit.map(a=>(
              <li key={a.id}>{new Date(a.createdAt).toLocaleString(lang)} · <b>{a.actor}</b> · {a.action} — {a.detail}</li>))}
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
          {Object.keys(obs.counters).length===0 && <p className="text-slate-400 text-sm mt-2">No counters recorded yet — they appear after alerts, triage or proposals.</p>}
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
        <label className="field-label text-sm mt-3" htmlFor="runbook-query">{t(lang,'search')}
        <span className="flex gap-2">
          <input id="runbook-query" maxLength={500} className="flex-1 min-w-0 bg-slate-800 border border-slate-600 rounded-lg p-2"
            placeholder="e.g. checkout latency p95" value={rbQuery} onChange={e=>setRbQuery(e.target.value)}
            onKeyDown={e=>{ if(e.key==='Enter'&&rbQuery.trim()&&!busy) runSearch(); }} />
          <button disabled={busy||!rbQuery.trim()} title={!rbQuery.trim()?t(lang,'enterQuery'):busy?t(lang,'busyReason'):undefined} aria-describedby="search-reason" className="primary-action bg-amber-500 text-black font-semibold rounded-lg px-4 py-2 disabled:opacity-50"
            onClick={runSearch}>{t(lang,'search')}</button>
        </span></label>
        {!rbQuery.trim() && <p id="search-reason" className="text-xs text-slate-400 mt-1">{t(lang,'enterQuery')}</p>}
        {rbSearched && !busy && <p className="text-xs text-slate-400 mt-3">Results for “{searchedQuery}”{rbQuery.trim()!==searchedQuery?' — query changed, press Search again':''}</p>}
        {rbSearched && rbHits.length===0 && !busy && <p className="text-slate-400 text-sm mt-3">{t(lang,'noHits')}</p>}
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
