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
    public record CitationView(String runbookTitle,String runbookSlug,String section,String excerpt,double score) {}
    public record TriageView(UUID id,UUID incidentId,String summary,String probableCause,Severity suggestedSeverity,
                             List<String> suggestedActions,List<CitationView> citations,String provider,
                             Instant createdAt,String createdBy) {
        public static TriageView of(TriageResult r){
            List<CitationView> cites = r.getCitations().isBlank() ? List.of() :
                java.util.Arrays.stream(r.getCitations().split("\n")).map(line -> {
                    String[] parts=line.split(" \\| ",4);
                    double score=0;
                    if(parts.length>2){ try{ score=Double.parseDouble(parts[2].replace("score ","").trim()); }catch(Exception ignored){} }
                    return new CitationView(parts[0],"",parts.length>1?parts[1]:"",parts.length>3?parts[3]:"",score);
                }).toList();
            return new TriageView(r.getId(),r.getIncident().getId(),r.getSummary(),r.getProbableCause(),
                r.getSuggestedSeverity(),
                r.getSuggestedActions().isBlank()?List.of():List.of(r.getSuggestedActions().split("\n")),
                cites,r.getProvider(),r.getCreatedAt(),r.getCreatedBy());
        }
    }
    public record RunbookView(UUID id,String slug,String title,String service) {
        public static RunbookView of(Runbook r){ return new RunbookView(r.getId(),r.getSlug(),r.getTitle(),r.getService()); }
    }
    public record AiStatusView(boolean providerConfigured,String provider,String embeddingMode) {}
}
