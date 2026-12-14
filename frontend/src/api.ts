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
let credentials = sessionStorage.getItem('beacon-auth') ?? '';
export function setCredentials(user:string, pass:string){
  credentials = btoa(`${user}:${pass}`); sessionStorage.setItem('beacon-auth', credentials);
}
export function currentUser(){ try { return credentials?atob(credentials).split(':')[0]:''; } catch { return ''; } }
export function clearCredentials(){ credentials=''; sessionStorage.removeItem('beacon-auth'); }
async function req<T>(path:string, init:RequestInit={}):Promise<T>{
  const ctrl = new AbortController();
  const timer = setTimeout(()=>ctrl.abort(), 90000);
  let res: Response;
  try { res = await fetch(`${API_BASE}${path}`, { ...init, signal: ctrl.signal, headers:{
    'Content-Type':'application/json', ...(credentials?{Authorization:`Basic ${credentials}`}:{}), ...(init.headers??{}) }});
  } catch(e){ throw new Error(ctrl.signal.aborted ? 'Backend did not respond in 90s (free-tier wake-up). Press Refresh.' : String(e)); }
  finally { clearTimeout(timer); }
  if(!res.ok) throw new Error(`${res.status} ${(await res.text()).slice(0,160)}`);
  return res.json() as Promise<T>;
}
export const api = {
  list: () => req<Incident[]>('/api/incidents'),
  detail: (id:string) => req<IncidentDetail>(`/api/incidents/${id}`),
  setStatus: (id:string,status:IncidentStatus) =>
    req<Incident>(`/api/incidents/${id}/status`,{method:'PATCH',body:JSON.stringify({status})}),
  propose: (id:string,action:string,rationale:string) =>
    req<Proposal>(`/api/incidents/${id}/proposals`,{method:'POST',body:JSON.stringify({action,rationale})}),
  review: (id:string,approve:boolean) =>
    req<Proposal>(`/api/proposals/${id}/review`,{method:'POST',body:JSON.stringify({approve})}),
  triage: (id:string) => req<Triage>(`/api/incidents/${id}/triage`,{method:'POST'}),
  triageHistory: (id:string) => req<Triage[]>(`/api/incidents/${id}/triage`),
  runbookSearch: (q:string) => req<Citation[]>(`/api/runbooks/search?q=${encodeURIComponent(q)}&limit=5`),
  aiStatus: () => req<AiStatus>('/api/ai/status'),
  observability: () => req<ObservabilitySummary>('/api/observability/summary'),
  ingestDemo: () => req<Incident>('/api/alerts',{method:'POST',body:JSON.stringify({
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
