package dev.saurabh.beacon.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
/** Append-only record of who changed what. Never updated after insert. */
@Entity @Table(name="audit_log", indexes=@Index(name="idx_audit_incident_time", columnList="incident_id, created_at"))
public class AuditLog {
    @Id private UUID id;
    @Column(name="incident_id") private UUID incidentId;
    @Column(nullable=false, length=120) private String actor;
    @Column(nullable=false, length=60) private String action;
    @Column(nullable=false, length=1000) private String detail;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    protected AuditLog() {}
    public AuditLog(UUID incidentId,String actor,String action,String detail,Instant now){
        this.id=UUID.randomUUID(); this.incidentId=incidentId; this.actor=actor;
        this.action=action; this.detail=detail; this.createdAt=now;
    }
    public UUID getId(){return id;} public UUID getIncidentId(){return incidentId;}
    public String getActor(){return actor;} public String getAction(){return action;}
    public String getDetail(){return detail;} public Instant getCreatedAt(){return createdAt;}
}
