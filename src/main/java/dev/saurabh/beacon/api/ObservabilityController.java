package dev.saurabh.beacon.api;
import dev.saurabh.beacon.observability.BeaconMetrics;
import dev.saurabh.beacon.service.RunbookService;
import dev.saurabh.beacon.service.TriageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;
/**
 * Phase 4 console status summary: business counter totals + honest AI mode.
 * Safe for VIEWER+ (no secrets, no raw metrics dump). The full Prometheus
 * scrape endpoint /actuator/prometheus is ADMIN-only; health stays public.
 */
@RestController @RequestMapping({"/api/v1/observability","/api/observability"}) // canonical v1; legacy alias
@Tag(name="Observability", description="Phase 4: metrics summary for the console (full Prometheus endpoint is ADMIN-only)")
public class ObservabilityController {
    private final BeaconMetrics metrics;
    private final TriageService triage;
    private final RunbookService runbooks;
    public ObservabilityController(BeaconMetrics metrics,TriageService triage,RunbookService runbooks){
        this.metrics=metrics; this.triage=triage; this.runbooks=runbooks;
    }
    public record Summary(String version,boolean providerConfigured,String provider,
                          String embeddingMode,Map<String,Long> counters) {}
    @GetMapping("/summary")
    @Operation(summary="Business metric totals + AI provider mode (VIEWER read-only allowed)")
    public Summary summary(){
        return new Summary("1.0.0",triage.providerConfigured(),triage.providerLabel(),
            runbooks.embeddingMode(),metrics.summary());
    }
}
