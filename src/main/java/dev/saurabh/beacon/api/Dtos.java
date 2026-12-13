package dev.saurabh.beacon.api;
import dev.saurabh.beacon.domain.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public final class Dtos {
    private Dtos() {}
    public record AlertRequest(
        @NotBlank @Size(max=180) String title,
        @NotBlank @Size(max=80) String source,
        @NotBlank @Size(max=4000) String summary,
        @NotNull Severity severity,
        @NotNull Instant occurredAt,
        @Size(max=120) String externalId) {}
    public record IncidentView(UUID id,String title,String source,Severity severity,IncidentStatus status,
                               Instant openedAt,Instant updatedAt,long evidenceCount) {
        public static IncidentView of(Incident i,long count){
            return new IncidentView(i.getId(),i.getTitle(),i.getSource(),i.getSeverity(),i.getStatus(),i.getOpenedAt(),i.getUpdatedAt(),count);
        }
    }
    public record EvidenceView(UUID id,String source,Instant observedAt,String summary,String externalId) {
        public static EvidenceView of(Evidence e){ return new EvidenceView(e.getId(),e.getSource(),e.getObservedAt(),e.getSummary(),e.getExternalId()); }
    }
    public record ProposalView(UUID id,UUID incidentId,String action,String rationale,ApprovalState approvalState,
                               Instant createdAt,String createdBy,Instant reviewedAt,String reviewedBy) {
        public static ProposalView of(ActionProposal p){
            return new ProposalView(p.getId(),p.getIncident().getId(),p.getAction(),p.getRationale(),p.getApprovalState(),p.getCreatedAt(),p.getCreatedBy(),p.getReviewedAt(),p.getReviewedBy());
        }
    }
    public record AuditView(UUID id,String actor,String action,String detail,Instant createdAt) {
        public static AuditView of(AuditLog a){ return new AuditView(a.getId(),a.getActor(),a.getAction(),a.getDetail(),a.getCreatedAt()); }
    }
    public record IncidentDetail(IncidentView incident,List<EvidenceView> evidence,List<ProposalView> proposals,List<AuditView> audit) {}
    public record StatusRequest(@NotNull IncidentStatus status) {}
    public record ProposalRequest(@NotBlank @Size(max=240) String action,@NotBlank @Size(max=1000) String rationale) {}
    public record ReviewRequest(boolean approve) {}
}
