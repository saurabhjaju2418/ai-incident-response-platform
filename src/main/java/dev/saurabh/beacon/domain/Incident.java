package dev.saurabh.beacon.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="incidents", indexes=@Index(name="idx_incident_status_opened", columnList="status, opened_at"))
public class Incident {
    @Id private UUID id;
    @Column(nullable=false, unique=true, length=64) private String fingerprint;
    @Column(nullable=false, length=180) private String title;
    @Column(nullable=false, length=80) private String source;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=16) private Severity severity;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=16) private IncidentStatus status = IncidentStatus.OPEN;
    @Column(name="opened_at", nullable=false) private Instant openedAt;
    @Column(name="updated_at", nullable=false) private Instant updatedAt;
    @Version private long version;
    protected Incident() {}
    public Incident(String fingerprint,String title,String source,Severity severity,Instant now){
        this.id=UUID.randomUUID(); this.fingerprint=fingerprint; this.title=title; this.source=source;
        this.severity=severity; this.openedAt=now; this.updatedAt=now;
    }
    public UUID getId(){return id;} public String getTitle(){return title;} public String getSource(){return source;}
    public Severity getSeverity(){return severity;} public IncidentStatus getStatus(){return status;}
    public Instant getOpenedAt(){return openedAt;} public Instant getUpdatedAt(){return updatedAt;}
    public void elevate(Severity s, Instant now){ if(s.ordinal()>severity.ordinal()) severity=s; updatedAt=now; }
    public void touch(Instant now){ updatedAt=now; }
    public void setStatus(IncidentStatus s, Instant now){ status=s; updatedAt=now; }
}
