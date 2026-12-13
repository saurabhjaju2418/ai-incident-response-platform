package dev.saurabh.beacon.service;
import dev.saurabh.beacon.domain.*;
import dev.saurabh.beacon.observability.BeaconMetrics;
import dev.saurabh.beacon.repo.*;
import dev.saurabh.beacon.service.RunbookService.Citation;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
/**
 * Phase 2 triage. Retrieves runbook citations (RAG), then produces a summary,
 * probable cause, suggested severity and suggested actions.
 *  - With OPENAI_API_KEY set: real Spring AI ChatClient call, provider-labelled.
 *  - Without a key: deterministic local rule engine over incident + evidence +
 *    citations, honestly labelled "local fallback (no AI provider configured)".
 * Suggested actions become PENDING proposals. ADMIN approve/reject only.
 * Approval records a decision; nothing auto-executes.
 */
@Service
public class TriageService {
    public static final String FALLBACK_LABEL = "local fallback (no AI provider configured)";
    private final IncidentRepository incidents;
    private final EvidenceRepository evidence;
    private final ActionProposalRepository proposals;
    private final AuditLogRepository audit;
    private final TriageResultRepository triage;
    private final RunbookService runbooks;
    private final ObjectProvider<ChatClient.Builder> chatClientBuilder;
    private final BeaconMetrics metrics;
    private final boolean providerConfigured;
    private final String chatModel;
    public TriageService(IncidentRepository incidents,EvidenceRepository evidence,
                         ActionProposalRepository proposals,AuditLogRepository audit,
                         TriageResultRepository triage,RunbookService runbooks,
                         ObjectProvider<ChatClient.Builder> chatClientBuilder,BeaconMetrics metrics,
                         @Value("${OPENAI_API_KEY:}") String apiKey,
                         @Value("${OPENAI_CHAT_MODEL:gpt-5-mini}") String chatModel){
        this.incidents=incidents; this.evidence=evidence; this.proposals=proposals; this.audit=audit;
        this.triage=triage; this.runbooks=runbooks; this.chatClientBuilder=chatClientBuilder; this.metrics=metrics;
        this.providerConfigured = apiKey!=null && !apiKey.isBlank();
        this.chatModel=chatModel;
    }
    public boolean providerConfigured(){ return providerConfigured; }
    public String providerLabel(){ return providerConfigured ? "spring-ai:openai:"+chatModel : FALLBACK_LABEL; }

    @Transactional
    public TriageResult runTriage(UUID incidentId,String actor){
        Incident incident=incidents.findById(incidentId)
            .orElseThrow(() -> new EntityNotFoundException("Incident not found"));
        List<Evidence> ev=evidence.findByIncidentIdOrderByObservedAtAsc(incidentId);
        String query=incident.getTitle()+" "+incident.getSource()+" "+
            String.join(" ",ev.stream().map(Evidence::getSummary).toList());
        List<Citation> citations=runbooks.search(query,4);
        Draft draft = providerConfigured ? providerDraft(incident,ev,citations) : null;
        String provider=providerLabel();
        if(draft==null){ draft=fallbackDraft(incident,ev,citations);
            if(providerConfigured) provider="local fallback (AI provider call failed)"; }
        Instant now=Instant.now();
        String citationText=String.join("\n",citations.stream()
            .map(c->c.runbookTitle()+" | "+c.section()+" | score "+c.score()+" | "+c.excerpt()).toList());
        TriageResult result=triage.save(new TriageResult(incident,draft.summary(),draft.probableCause(),
            draft.severity(),String.join("\n",draft.actions()),citationText,provider,actor,now));
        for(String action : draft.actions()){
            String trimmed=action.length()>240?action.substring(0,240):action;
            proposals.save(new ActionProposal(incident,trimmed,
                "Suggested by triage ("+provider+"). Human approval required; nothing auto-executes.",actor,now));
        }
        audit.save(new AuditLog(incidentId,actor,"TRIAGE_CREATED",
            "Triage via "+provider+": "+draft.actions().size()+" suggested action(s) proposed for approval",now));
        metrics.triageRun(provider.startsWith("spring-ai")?"provider":"local-fallback");
        draft.actions().forEach(a -> metrics.proposalCreated("triage"));
        return result;
    }
    @Transactional(readOnly=true)
    public List<TriageResult> listForIncident(UUID incidentId){
        if(!incidents.existsById(incidentId)) throw new EntityNotFoundException("Incident not found");
        return triage.findByIncidentIdOrderByCreatedAtDesc(incidentId);
    }
    record Draft(String summary,String probableCause,Severity severity,List<String> actions) {}

    private Draft providerDraft(Incident incident,List<Evidence> ev,List<Citation> citations){
        try{
            ChatClient.Builder builder=chatClientBuilder.getIfAvailable();
            if(builder==null) return null;
            String prompt="You are an incident triage assistant. Use only the incident, evidence and runbook excerpts below. "
                +"Reply in exactly this format, one item per line:\n"
                +"SUMMARY: <one sentence>\nCAUSE: <probable cause, one or two sentences>\n"
                +"SEVERITY: <LOW|MEDIUM|HIGH|CRITICAL>\nACTION: <suggested action>\nACTION: <suggested action>\n"
                +"Incident: "+incident.getTitle()+" (source "+incident.getSource()+", severity "+incident.getSeverity()
                +", status "+incident.getStatus()+")\nEvidence:\n"
                +String.join("\n",ev.stream().map(e->"- "+e.getObservedAt()+" "+e.getSummary()).toList())
                +"\nRunbook excerpts:\n"
                +String.join("\n",citations.stream().map(c->"["+c.runbookTitle()+" / "+c.section()+"] "+c.excerpt()).toList());
            String reply=builder.build().prompt().user(prompt).call().content();
            if(reply==null||reply.isBlank()) return null;
            String summary=null,cause=null; Severity sev=incident.getSeverity(); List<String> actions=new ArrayList<>();
            for(String line: reply.split("\n")){
                String t=line.trim();
                if(t.startsWith("SUMMARY:")) summary=t.substring(8).trim();
                else if(t.startsWith("CAUSE:")) cause=t.substring(6).trim();
                else if(t.startsWith("SEVERITY:")){ try{ sev=Severity.valueOf(t.substring(9).trim().toUpperCase(Locale.ROOT)); }catch(Exception ignored){} }
                else if(t.startsWith("ACTION:") && actions.size()<4) actions.add(t.substring(7).trim());
            }
            if(summary==null||cause==null||actions.isEmpty()) return null;
            return new Draft(clip(summary,2000),clip(cause,2000),sev,actions);
        }catch(Exception e){ return null; }
    }
    /** Deterministic rules over title/evidence keywords + top citation. Not an LLM. */
    Draft fallbackDraft(Incident incident,List<Evidence> ev,List<Citation> citations){
        String text=(incident.getTitle()+" "+String.join(" ",ev.stream().map(Evidence::getSummary).toList()))
            .toLowerCase(Locale.ROOT);
        String cause; List<String> actions=new ArrayList<>();
        if(contains(text,"latency","slow","p95","timeout")){
            cause="Latency pattern matches capacity saturation or a slow downstream dependency; check replica load, queue depth and the last deploy before acting.";
            actions.add("Check replica CPU, request queue depth and latency before/after the last deploy");
            actions.add("Scale the affected service replicas up if capacity-bound (reversible)");
        } else if(contains(text,"disk","storage","no space")){
            cause="Disk pressure pattern matches unrotated logs or a runaway writer filling the volume.";
            actions.add("Identify the largest directories and rotate/compress old logs");
            actions.add("Check whether debug logging was recently enabled");
        } else if(contains(text,"certificate","tls","expir")){
            cause="Certificate expiry risk: renewal automation may be failing or the certificate was issued manually.";
            actions.add("Verify certificate expiry, issuer and DNS challenge records");
            actions.add("Test renewal in staging, then schedule the production renewal window");
        } else if(contains(text,"connection pool","hikari","database","db ")){
            cause="Database connection pressure matches pool exhaustion, a connection leak, or long-running transactions.";
            actions.add("Compare active connections with pool size and look for long-running transactions");
            actions.add("Review recent deploys for unclosed database sessions");
        } else if(contains(text,"queue","lag","backlog","consumer")){
            cause="Queue backlog pattern matches consumer failure, a poison message, or downstream slowness.";
            actions.add("Check consumer health, restart count and downstream latency");
            actions.add("Look for a single poison message retrying and propose quarantine if found");
        } else if(contains(text,"error","5xx","exception","crash")){
            cause="Error spike pattern matches a bad deploy, config change, or downstream dependency outage; correlate start time with changes.";
            actions.add("Correlate spike start with deploys/config changes and read top exception types");
            actions.add("Prepare rollback of the correlated deploy for approval if one is identified");
        } else {
            cause="No strong keyword pattern matched; use the evidence timeline and cited runbook sections to narrow the cause.";
            actions.add("Review the evidence timeline and cited runbook sections with the owning team");
            actions.add("Check recent deploys and downstream dependency health");
        }
        if(!citations.isEmpty())
            cause=cause+" Top runbook match: "+citations.get(0).runbookTitle()+" / "+citations.get(0).section()+".";
        Severity sev=incident.getSeverity();
        if(contains(text,"critical","outage","down","expired","no space") && sev.ordinal()<Severity.HIGH.ordinal())
            sev=Severity.HIGH;
        if(ev.size()>=3 && sev==Severity.MEDIUM) sev=Severity.HIGH;
        String summary=incident.getTitle()+" on "+incident.getSource()+": "+ev.size()
            +" evidence item(s), current severity "+incident.getSeverity()+", status "+incident.getStatus()
            +". Suggested severity "+sev+" based on evidence pattern.";
        return new Draft(summary,cause,sev,actions);
    }
    private static boolean contains(String text,String... needles){
        for(String n:needles) if(text.contains(n)) return true; return false;
    }
    private static String clip(String s,int max){ return s.length()>max?s.substring(0,max):s; }
}
