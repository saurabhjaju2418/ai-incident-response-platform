package dev.saurabh.beacon.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="evidence", indexes=@Index(name="idx_evidence_incident_time", columnList="incident_id, observed_at"))
public class Evidence {
    @Id private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="incident_id", nullable=false) private Incident incident;
    @Column(nullable=false, length=80) private String source;
    @Column(name="observed_at", nullable=false) private Instant observedAt;
    @Column(nullable=false, length=4000) private String summary;
    @Column(name="external_id", length=120) private String externalId;
    protected Evidence() {}
    public Evidence(Incident incident,String source,Instant observedAt,String summary,String externalId){
        this.id=UUID.randomUUID(); this.incident=incident; this.source=source;
        this.observedAt=observedAt; this.summary=summary; this.externalId=externalId;
    }
    public UUID getId(){return id;} public String getSource(){return source;}
    public Instant getObservedAt(){return observedAt;} public String getSummary(){return summary;}
    public String getExternalId(){return externalId;} public Incident getIncident(){return incident;}
}
