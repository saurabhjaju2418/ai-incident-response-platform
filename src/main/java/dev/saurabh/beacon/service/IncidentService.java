package dev.saurabh.beacon.service;
import dev.saurabh.beacon.api.Dtos.*;
import dev.saurabh.beacon.domain.*;
import dev.saurabh.beacon.observability.BeaconMetrics;
import dev.saurabh.beacon.repo.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
@Service
public class IncidentService {
    private final IncidentRepository incidents;
    private final EvidenceRepository evidence;
    private final ActionProposalRepository proposals;
    private final AuditLogRepository audit;
    private final BeaconMetrics metrics;
    public IncidentService(IncidentRepository i,EvidenceRepository e,ActionProposalRepository p,AuditLogRepository a,BeaconMetrics m){
        incidents=i; evidence=e; proposals=p; audit=a; metrics=m;
    }
    /** Ingest one alert. Same normalized source+title correlates into one incident;
        a repeated externalId is idempotent (no duplicate evidence). */
    @Transactional
    public IncidentView ingest(AlertRequest req,String actor){
        if(req.externalId()!=null && !req.externalId().isBlank() && evidence.existsByExternalId(req.externalId())){
            Incident existing = incidents.findByFingerprint(fingerprint(req.source(),req.title()))
                .orElseThrow(() -> new IllegalStateException("Duplicate externalId for unknown incident"));
            metrics.alertIngested("duplicate");
            return IncidentView.of(existing, evidence.countByIncidentId(existing.getId()));
        }
        Instant now=Instant.now();
        boolean[] created={false};
        Incident incident = incidents.findByFingerprint(fingerprint(req.source(),req.title())).orElseGet(() -> {
            created[0]=true;
            return incidents.save(new Incident(fingerprint(req.source(),req.title()),req.title().trim(),req.source().trim(),req.severity(),now));
        });
        incident.elevate(req.severity(),now);
        if(incident.getStatus()==IncidentStatus.RESOLVED){ incident.setStatus(IncidentStatus.OPEN,now); }
        evidence.save(new Evidence(incident,req.source().trim(),req.occurredAt(),req.summary(),blankToNull(req.externalId())));
        audit.save(new AuditLog(incident.getId(),actor,created[0]?"INCIDENT_OPENED":"ALERT_CORRELATED",
            (created[0]?"Opened from alert: ":"Correlated alert: ")+req.title(),now));
        metrics.alertIngested(created[0]?"created":"correlated");
        if(created[0]) metrics.incidentCreated();
        return IncidentView.of(incident, evidence.countByIncidentId(incident.getId()));
    }
    @Transactional(readOnly=true)
    public List<IncidentView> list(){
        return incidents.findAllByOrderByOpenedAtDesc().stream()
            .map(i -> IncidentView.of(i, evidence.countByIncidentId(i.getId()))).toList();
    }
    @Transactional(readOnly=true)
    public IncidentDetail detail(UUID id){
        Incident i=require(id);
        return new IncidentDetail(IncidentView.of(i,evidence.countByIncidentId(id)),
            evidence.findByIncidentIdOrderByObservedAtAsc(id).stream().map(EvidenceView::of).toList(),
            proposals.findByIncidentIdOrderByCreatedAtDesc(id).stream().map(ProposalView::of).toList(),
            audit.findByIncidentIdOrderByCreatedAtAsc(id).stream().map(AuditView::of).toList());
    }
    @Transactional
    public IncidentView updateStatus(UUID id,IncidentStatus status,String actor){
        Incident i=require(id); Instant now=Instant.now();
        IncidentStatus before=i.getStatus(); i.setStatus(status,now);
        audit.save(new AuditLog(id,actor,"STATUS_CHANGED",before+" -> "+status,now));
        return IncidentView.of(i,evidence.countByIncidentId(id));
    }
    @Transactional
    public ProposalView propose(UUID id,ProposalRequest req,String actor){
        Incident i=require(id); Instant now=Instant.now();
        ActionProposal p=proposals.save(new ActionProposal(i,req.action(),req.rationale(),actor,now));
        audit.save(new AuditLog(id,actor,"PROPOSAL_CREATED",req.action(),now));
        metrics.proposalCreated("api");
        return ProposalView.of(p);
    }
    /** Records the human decision only. Approval never executes the action. */
    @Transactional
    public ProposalView review(UUID proposalId,boolean approve,String actor){
        ActionProposal p=proposals.findById(proposalId).orElseThrow(() -> new EntityNotFoundException("Proposal not found"));
        if(p.getApprovalState()!=ApprovalState.PENDING) throw new IllegalStateException("Proposal has already been reviewed");
        Instant now=Instant.now(); p.review(approve,actor,now);
        audit.save(new AuditLog(p.getIncident().getId(),actor,approve?"PROPOSAL_APPROVED":"PROPOSAL_REJECTED",p.getAction(),now));
        metrics.proposalReviewed(approve);
        return ProposalView.of(p);
    }
    private Incident require(UUID id){ return incidents.findById(id).orElseThrow(() -> new EntityNotFoundException("Incident not found")); }
    private static String blankToNull(String s){ return s==null||s.isBlank()?null:s.trim(); }
    static String fingerprint(String source,String title){
        try{
            String normalized=(source.trim().toLowerCase(Locale.ROOT)+"|"+title.trim().toLowerCase(Locale.ROOT)).replaceAll("\\s+"," ");
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8)));
        }catch(Exception e){ throw new IllegalStateException("Fingerprint unavailable",e); }
    }
}
