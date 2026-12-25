package dev.saurabh.beacon.observability;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import java.util.LinkedHashMap;
import java.util.Map;
/**
 * Phase 4 business metrics (Micrometer). Exposed at /actuator/prometheus
 * (ADMIN only) and summarised for the console at /api/v1/observability/summary (legacy /api/observability/summary alias kept).
 * Prometheus names: beacon_alerts_ingested_total, beacon_incidents_total,
 * beacon_triage_runs_total, beacon_mcp_tool_calls_total,
 * beacon_proposals_total, beacon_proposals_reviewed_total.
 */
@Component
public class BeaconMetrics {
    private final MeterRegistry registry;
    public BeaconMetrics(MeterRegistry registry){ this.registry=registry; }

    public void alertIngested(String outcome){ counter("beacon.alerts.ingested","outcome",outcome).increment(); }
    public void incidentCreated(){ counter("beacon.incidents.created").increment(); }
    public void triageRun(String providerKind){ counter("beacon.triage.runs","provider",providerKind).increment(); }
    public void mcpToolCall(String tool){ counter("beacon.mcp.tool.calls","tool",tool).increment(); }
    public void proposalCreated(String source){ counter("beacon.proposals.created","source",source).increment(); }
    public void proposalReviewed(boolean approved){
        counter("beacon.proposals.reviewed","decision",approved?"approved":"rejected").increment(); }

    private Counter counter(String name,String... tags){
        return Counter.builder(name).tags(tags).register(registry);
    }
    /** Flat totals across all tag values, for the console status panel. */
    public Map<String,Long> summary(){
        Map<String,Long> out=new LinkedHashMap<>();
        for(String name:new String[]{"beacon.alerts.ingested","beacon.incidents.created",
                "beacon.triage.runs","beacon.mcp.tool.calls",
                "beacon.proposals.created","beacon.proposals.reviewed"}){
            double total=registry.find(name).counters().stream().mapToDouble(Counter::count).sum();
            out.put(name,(long)total);
        }
        return out;
    }
}
