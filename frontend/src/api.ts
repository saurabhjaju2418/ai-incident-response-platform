export const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/$/, '') ?? 'http://localhost:8080';
export type Severity = 'LOW'|'MEDIUM'|'HIGH'|'CRITICAL';
export type IncidentStatus = 'OPEN'|'ACKNOWLEDGED'|'RESOLVED';
export interface Incident { id:string; title:string; source:string; severity:Severity; status:IncidentStatus;
  openedAt:string; updatedAt:string; evidenceCount:number }
export interface Evidence { id:string; source:string; observedAt:string; summary:string; externalId?:string }
export interface Proposal { id:string; incidentId:string; action:string; rationale:string;
  approvalState:'PENDING'|'APPROVED'|'REJECTED'; createdAt:string; createdBy?:string; reviewedAt?:string; reviewedBy?:string }
export interface Audit { id:string; actor:string; action:string; detail:string; createdAt:string }
export interface IncidentDetail { incident:Incident; evidence:Evidence[]; proposals:Proposal[]; audit:Audit[] }
export interface Citation { runbookTitle:string; runbookSlug:string; section:string; excerpt:string; score:number }
export interface Triage { id:string; incidentId:string; summary:string; probableCause:string;
  suggestedSeverity:Severity; suggestedActions:string[]; citations:Citation[]; provider:string;
  createdAt:string; createdBy?:string }
export interface AiStatus { providerConfigured:boolean; provider:string; embeddingMode:string }
export interface ObservabilitySummary { version:string; providerConfigured:boolean; provider:string;
  embeddingMode:string; counters:Record<string,number> }
let credentials = ''; try { credentials = sessionStorage.getItem('beacon-auth') ?? ''; } catch { /* storage blocked: session-only login still works in memory */ }
export function setCredentials(user:string, pass:string){
  credentials = btoa(`${user}:${pass}`); try { sessionStorage.setItem('beacon-auth', credentials); } catch { /* in-memory only */ }
}
export function currentUser(){ try { return credentials?atob(credentials).split(':')[0]:''; } catch { return ''; } }
export function clearCredentials(){ credentials=''; try { sessionStorage.removeItem('beacon-auth'); } catch { /* ignore */ } }
async function req<T>(path:string, init:RequestInit={}):Promise<T>{
  const ctrl = new AbortController();
  const timer = setTimeout(()=>ctrl.abort(), 150000); // observed cold wake >90s; 150s covers 2-3 min copy
  let res: Response;
  try { res = await fetch(`${API_BASE}${path}`, { ...init, signal: ctrl.signal, headers:{
    'Content-Type':'application/json', ...(credentials?{Authorization:`Basic ${credentials}`}:{}), ...(init.headers??{}) }});
  } catch(e){ throw new Error(ctrl.signal.aborted ? 'Backend did not respond in 150s (free-tier wake-up). Press Refresh.' : String(e)); }
  finally { clearTimeout(timer); }
  const text = await res.text();
  if(!res.ok){ let detail=text.slice(0,160);
    try { const j=JSON.parse(text); if(j && typeof j.error==='string' && j.error!=='Bad Request' && j.error!=='Forbidden') detail=j.error; } catch { /* plain text */ }
    throw new Error(`${res.status} ${detail}`); }
  return (text ? JSON.parse(text) : null) as T;
}
export const api = {
  list: () => req<Incident[]>('/api/v1/incidents'),
  detail: (id:string) => req<IncidentDetail>(`/api/v1/incidents/${id}`),
  setStatus: (id:string,status:IncidentStatus) =>
    req<Incident>(`/api/v1/incidents/${id}/status`,{method:'PATCH',body:JSON.stringify({status})}),
  propose: (id:string,action:string,rationale:string) =>
    req<Proposal>(`/api/v1/incidents/${id}/proposals`,{method:'POST',body:JSON.stringify({action,rationale})}),
  review: (id:string,approve:boolean) =>
    req<Proposal>(`/api/v1/proposals/${id}/review`,{method:'POST',body:JSON.stringify({approve})}),
  triage: (id:string) => req<Triage>(`/api/v1/incidents/${id}/triage`,{method:'POST'}),
  triageHistory: (id:string) => req<Triage[]>(`/api/v1/incidents/${id}/triage`),
  runbookSearch: (q:string) => req<Citation[]>(`/api/v1/runbooks/search?q=${encodeURIComponent(q)}&limit=5`),
  aiStatus: () => req<AiStatus>('/api/v1/ai/status'),
  observability: () => req<ObservabilitySummary>('/api/v1/observability/summary'),
  ingestDemo: () => req<Incident>('/api/v1/alerts',{method:'POST',body:JSON.stringify({
    title:'Demo alert from console', source:'console', summary:'Sent from the Beacon ops console demo button.',
    severity:'MEDIUM', occurredAt:new Date().toISOString(), externalId:`console-${Date.now()}`})}),
};
/** Clearly-labelled sample data, shown only when the backend is unreachable
    (e.g. Render free tier waking up). Never presented as live data. */
export const SAMPLE: Incident[] = [
  { id:'sample-1', title:'Checkout latency elevated (sample)', source:'payments', severity:'CRITICAL',
    status:'OPEN', openedAt:new Date(Date.now()-42*60000).toISOString(), updatedAt:new Date().toISOString(), evidenceCount:2 },
  { id:'sample-2', title:'Disk usage above 85% (sample)', source:'infra', severity:'MEDIUM',
    status:'ACKNOWLEDGED', openedAt:new Date(Date.now()-3*3600000).toISOString(), updatedAt:new Date().toISOString(), evidenceCount:1 },
];
