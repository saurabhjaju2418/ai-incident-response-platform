package dev.saurabh.beacon.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
/**
 * One triage run for an incident. Suggestions only: suggested actions are also
 * recorded as PENDING ActionProposals for ADMIN approve/reject. Nothing executes.
 * provider records honestly whether a real AI provider or the local fallback ran.
 */
@Entity @Table(name="triage_results", indexes=@Index(name="idx_triage_incident_time", columnList="incident_id, created_at"))
public class TriageResult {
    @Id private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="incident_id", nullable=false) private Incident incident;
    @Column(nullable=false, length=2000) private String summary;
    @Column(name="probable_cause", nullable=false, length=2000) private String probableCause;
    @Enumerated(EnumType.STRING) @Column(name="suggested_severity", nullable=false, length=16) private Severity suggestedSeverity;
    @Column(name="suggested_actions", nullable=false, length=4000) private String suggestedActions;
    @Column(nullable=false, length=8000) private String citations;
    @Column(nullable=false, length=120) private String provider;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="created_by", length=120) private String createdBy;
    protected TriageResult() {}
    public TriageResult(Incident incident,String summary,String probableCause,Severity suggestedSeverity,
                        String suggestedActions,String citations,String provider,String createdBy,Instant now){
        this.id=UUID.randomUUID(); this.incident=incident; this.summary=summary; this.probableCause=probableCause;
        this.suggestedSeverity=suggestedSeverity; this.suggestedActions=suggestedActions; this.citations=citations;
        this.provider=provider; this.createdBy=createdBy; this.createdAt=now;
    }
    public UUID getId(){return id;} public Incident getIncident(){return incident;}
    public String getSummary(){return summary;} public String getProbableCause(){return probableCause;}
    public Severity getSuggestedSeverity(){return suggestedSeverity;}
    public String getSuggestedActions(){return suggestedActions;} public String getCitations(){return citations;}
    public String getProvider(){return provider;} public Instant getCreatedAt(){return createdAt;}
    public String getCreatedBy(){return createdBy;}
}
