package dev.saurabh.beacon.api;
import dev.saurabh.beacon.api.Dtos.*;
import dev.saurabh.beacon.service.IncidentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;
@RestController @RequestMapping({"/api/v1","/api"}) @Tag(name="Incidents", description="Alert ingestion, incidents, evidence, proposals and audit")
public class IncidentController {
    private final IncidentService service;
    public IncidentController(IncidentService service){ this.service=service; }
    @PostMapping("/alerts") @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary="Ingest an alert (webhook). Correlates repeats; externalId makes retries idempotent.")
    public IncidentView ingest(@Valid @RequestBody AlertRequest req, Authentication auth){ return service.ingest(req,actor(auth)); }
    @GetMapping("/incidents") @Operation(summary="List incidents, newest first. Optional ?page=0&size=20 (size capped at 100; no params = first 100, same array shape as before)")
    public List<IncidentView> list(@RequestParam(defaultValue="0") int page,
                                   @RequestParam(defaultValue="100") int size){ return service.list(page, size); }
    @GetMapping("/incidents/{id}") @Operation(summary="Incident detail with evidence timeline, proposals and audit log")
    public IncidentDetail detail(@PathVariable UUID id){ return service.detail(id); }
    @GetMapping("/incidents/{id}/evidence") @Operation(summary="Evidence timeline only")
    public List<EvidenceView> evidence(@PathVariable UUID id){ return service.detail(id).evidence(); }
    @PatchMapping("/incidents/{id}/status") @Operation(summary="Acknowledge or resolve (RESPONDER or ADMIN)")
    public IncidentView status(@PathVariable UUID id,@Valid @RequestBody StatusRequest req,Authentication auth){
        return service.updateStatus(id,req.status(),actor(auth));
    }
    @PostMapping("/incidents/{id}/proposals") @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary="Propose a response action for human review (never auto-executed)")
    public ProposalView propose(@PathVariable UUID id,@Valid @RequestBody ProposalRequest req,Authentication auth){
        return service.propose(id,req,actor(auth));
    }
    @PostMapping("/proposals/{id}/review") @Operation(summary="Approve or reject a proposal (ADMIN only). Records decision; executes nothing.")
    public ProposalView review(@PathVariable UUID id,@RequestBody ReviewRequest req,Authentication auth){
        return service.review(id,req.approve(),actor(auth));
    }
    private static String actor(Authentication auth){ return auth==null?"webhook":auth.getName(); }
}
