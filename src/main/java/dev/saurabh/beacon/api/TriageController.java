package dev.saurabh.beacon.api;
import dev.saurabh.beacon.api.Dtos.*;
import dev.saurabh.beacon.service.RunbookService;
import dev.saurabh.beacon.service.TriageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;
@RestController @RequestMapping({"/api/v1","/api"}) @Validated // canonical /api/v1; unversioned /api kept as backward-compatible alias
@Tag(name="AI triage", description="Phase 2: runbook RAG citations + triage suggestions behind human approval")
public class TriageController {
    private final TriageService triage;
    private final RunbookService runbooks;
    public TriageController(TriageService triage,RunbookService runbooks){ this.triage=triage; this.runbooks=runbooks; }
    @PostMapping("/incidents/{id}/triage") @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary="Run triage (RESPONDER/ADMIN). Suggestions become PENDING proposals; nothing auto-executes.")
    public TriageView run(@PathVariable UUID id,Authentication auth){
        return TriageView.of(triage.runTriage(id,auth==null?"system":auth.getName()));
    }
    @GetMapping("/incidents/{id}/triage")
    @Operation(summary="Triage history for an incident, newest first (VIEWER read-only allowed)")
    public List<TriageView> list(@PathVariable UUID id){
        return triage.listForIncident(id).stream().map(TriageView::of).toList();
    }
    @GetMapping("/runbooks")
    @Operation(summary="List seeded runbooks in the RAG corpus")
    public List<RunbookView> runbooks(){ return runbooks.listRunbooks().stream().map(RunbookView::of).toList(); }
    @GetMapping("/runbooks/search")
    @Operation(summary="Search runbook chunks by similarity; hits carry runbook + section citations")
    public List<CitationView> search(@RequestParam @NotBlank @Size(max=500) String q,
                                     @RequestParam(defaultValue="5") @Min(1) @Max(10) int limit){
        return runbooks.search(q,limit).stream()
            .map(c->new CitationView(c.runbookTitle(),c.runbookSlug(),c.section(),c.excerpt(),c.score())).toList();
    }
    @GetMapping("/ai/status")
    @Operation(summary="Honest AI provider status: real provider or labelled local fallback")
    public AiStatusView status(){
        return new AiStatusView(triage.providerConfigured(),triage.providerLabel(),runbooks.embeddingMode());
    }
}
