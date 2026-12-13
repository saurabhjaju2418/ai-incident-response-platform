package dev.saurabh.beacon.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="action_proposals")
public class ActionProposal {
    @Id private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="incident_id", nullable=false) private Incident incident;
    @Column(nullable=false, length=240) private String action;
    @Column(nullable=false, length=1000) private String rationale;
    @Enumerated(EnumType.STRING) @Column(name="approval_state", nullable=false, length=16) private ApprovalState approvalState = ApprovalState.PENDING;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="created_by", length=120) private String createdBy;
    @Column(name="reviewed_at") private Instant reviewedAt;
    @Column(name="reviewed_by", length=120) private String reviewedBy;
    protected ActionProposal() {}
    public ActionProposal(Incident incident,String action,String rationale,String createdBy,Instant now){
        this.id=UUID.randomUUID(); this.incident=incident; this.action=action; this.rationale=rationale;
        this.createdBy=createdBy; this.createdAt=now;
    }
    public UUID getId(){return id;} public Incident getIncident(){return incident;}
    public String getAction(){return action;} public String getRationale(){return rationale;}
    public ApprovalState getApprovalState(){return approvalState;} public Instant getCreatedAt(){return createdAt;}
    public String getCreatedBy(){return createdBy;} public Instant getReviewedAt(){return reviewedAt;}
    public String getReviewedBy(){return reviewedBy;}
    public void review(boolean approve,String reviewer,Instant now){
        approvalState = approve ? ApprovalState.APPROVED : ApprovalState.REJECTED;
        reviewedBy=reviewer; reviewedAt=now;
    }
}
