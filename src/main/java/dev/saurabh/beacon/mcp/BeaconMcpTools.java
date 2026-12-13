package dev.saurabh.beacon.mcp;
import dev.saurabh.beacon.api.Dtos.*;
import dev.saurabh.beacon.domain.AuditLog;
import dev.saurabh.beacon.observability.BeaconMetrics;
import dev.saurabh.beacon.repo.AuditLogRepository;
import dev.saurabh.beacon.service.IncidentService;
import dev.saurabh.beacon.service.RunbookService;
import dev.saurabh.beacon.service.TriageService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
/**
 * Phase 3 — Beacon MCP server tools (Streamable HTTP at /mcp, Spring AI 2.1).
 *
 * Security model (enforced here AND by the HTTP security chain on /mcp):
 *  - Unauthenticated calls never reach a tool: /mcp requires authentication
 *    (demo Basic users, OIDC JWT in the oidc profile, or the BEACON_MCP_TOKEN
 *    bearer service token, which maps to a RESPONDER service account).
 *  - Read tools: any authenticated role (VIEWER and above).
 *  - propose_action / run_triage: RESPONDER or ADMIN. They only create
 *    PENDING proposals — no MCP tool executes an action, ever.
 *  - review_proposal: ADMIN only, records the human decision, audit-logged.
 *    Approval is a recorded decision; execution stays outside Beacon.
 *  - Every tool call is rate-limited per actor and written to the audit log.
 */
@Component
public class BeaconMcpTools {
    static final int MAX_CALLS_PER_MINUTE = 60;
    private final IncidentService incidents;
    private final TriageService triage;
    private final RunbookService runbooks;
    private final AuditLogRepository audit;
    private final BeaconMetrics metrics;
    private final Map<String, long[]> windows = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> counts = new ConcurrentHashMap<>();

    public BeaconMcpTools(IncidentService incidents, TriageService triage,
                          RunbookService runbooks, AuditLogRepository audit, BeaconMetrics metrics) {
        this.incidents = incidents; this.triage = triage;
        this.runbooks = runbooks; this.audit = audit; this.metrics = metrics;
    }

    // ---------- read-only tools (VIEWER+) ----------

    @McpTool(name = "list_incidents",
        description = "List Beacon incidents, newest first. Read-only. Optional limit (default 20, max 100).",
        annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public List<IncidentView> listIncidents(
            @McpToolParam(description = "Maximum incidents to return (1-100, default 20)", required = false) Integer limit) {
        guard("list_incidents", null);
        int n = limit == null ? 20 : Math.max(1, Math.min(limit, 100));
        List<IncidentView> all = incidents.list();
        return all.size() <= n ? all : all.subList(0, n);
    }

    @McpTool(name = "get_incident",
        description = "Get one incident with its evidence timeline, action proposals and audit log. Read-only.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public IncidentDetail getIncident(
            @McpToolParam(description = "Incident UUID (from list_incidents)") String incidentId) {
        UUID id = parseId(incidentId, "incidentId");
        guard("get_incident", id);
        return incidents.detail(id);
    }

    @McpTool(name = "search_runbooks",
        description = "Search the seeded runbook corpus by similarity. Hits carry runbook title, section and score for citation. Read-only.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public List<CitationView> searchRunbooks(
            @McpToolParam(description = "Search query, e.g. 'checkout latency p95'") String query,
            @McpToolParam(description = "Maximum hits (1-10, default 5)", required = false) Integer limit) {
        guard("search_runbooks", null);
        if (query == null || query.isBlank() || query.length() > 500)
            throw new IllegalArgumentException("query must be 1-500 characters");
        int n = limit == null ? 5 : Math.max(1, Math.min(limit, 10));
        return runbooks.search(query.trim(), n).stream()
            .map(c -> new CitationView(c.runbookTitle(), c.runbookSlug(), c.section(), c.excerpt(), c.score()))
            .toList();
    }

    @McpTool(name = "get_triage",
        description = "Triage history for an incident, newest first: summary, probable cause, suggested actions, runbook citations, provider label. Read-only.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public List<TriageView> getTriage(
            @McpToolParam(description = "Incident UUID (from list_incidents)") String incidentId) {
        UUID id = parseId(incidentId, "incidentId");
        guard("get_triage", id);
        return triage.listForIncident(id).stream().map(TriageView::of).toList();
    }

    @McpTool(name = "ai_status",
        description = "Honest AI provider status: whether a real Spring AI provider is configured or the labelled local fallback is running, plus the embedding mode. Read-only.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false))
    public AiStatusView aiStatus() {
        guard("ai_status", null);
        return new AiStatusView(triage.providerConfigured(), triage.providerLabel(), runbooks.embeddingMode());
    }

    // ---------- gated write tools (never execute) ----------

    @McpTool(name = "run_triage",
        description = "Run AI triage for an incident (RESPONDER or ADMIN). Suggested actions become PENDING proposals for human approval; nothing auto-executes.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false, idempotentHint = false, openWorldHint = false))
    public TriageView runTriage(
            @McpToolParam(description = "Incident UUID (from list_incidents)") String incidentId) {
        UUID id = parseId(incidentId, "incidentId");
        String actor = guard("run_triage", id, "RESPONDER", "ADMIN");
        return TriageView.of(triage.runTriage(id, actor));
    }

    @McpTool(name = "propose_action",
        description = "Propose a response action for an incident (RESPONDER or ADMIN). Creates a PENDING proposal only; an ADMIN must approve it and Beacon never executes actions.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false, idempotentHint = false, openWorldHint = false))
    public ProposalView proposeAction(
            @McpToolParam(description = "Incident UUID (from list_incidents)") String incidentId,
            @McpToolParam(description = "The proposed action, max 240 characters") String action,
            @McpToolParam(description = "Why this action is safe and appropriate, max 1000 characters") String rationale) {
        UUID id = parseId(incidentId, "incidentId");
        String actor = guard("propose_action", id, "RESPONDER", "ADMIN");
        if (action == null || action.isBlank() || action.length() > 240)
            throw new IllegalArgumentException("action must be 1-240 characters");
        if (rationale == null || rationale.isBlank() || rationale.length() > 1000)
            throw new IllegalArgumentException("rationale must be 1-1000 characters");
        return incidents.propose(id, new ProposalRequest(action.trim(), rationale.trim()), actor);
    }

    @McpTool(name = "review_proposal",
        description = "Approve or reject a PENDING proposal (ADMIN only). Records the human decision in the audit log; approval never executes the action.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false, idempotentHint = false, openWorldHint = false))
    public ProposalView reviewProposal(
            @McpToolParam(description = "Proposal UUID (from get_incident proposals)") String proposalId,
            @McpToolParam(description = "true to approve, false to reject") Boolean approve) {
        UUID id = parseId(proposalId, "proposalId");
        String actor = guard("review_proposal", null, "ADMIN");
        if (approve == null) throw new IllegalArgumentException("approve is required (true or false)");
        return incidents.review(id, approve, actor);
    }

    // ---------- guard: auth, role, rate limit, audit ----------

    private String guard(String tool, UUID incidentId, String... anyRole) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName()))
            throw new AccessDeniedException("MCP tool '" + tool + "' requires authentication");
        Set<String> roles = new HashSet<>();
        auth.getAuthorities().forEach(a -> {
            String r = a.getAuthority();
            roles.add(r.startsWith("ROLE_") ? r.substring(5) : r);
        });
        if (anyRole.length == 0) {
            if (Collections.disjoint(roles, Set.of("VIEWER", "RESPONDER", "ADMIN")))
                throw new AccessDeniedException("MCP tool '" + tool + "' requires VIEWER role or above");
        } else if (Collections.disjoint(roles, Set.of(anyRole))) {
            throw new AccessDeniedException("MCP tool '" + tool + "' requires role " + String.join(" or ", anyRole));
        }
        rateLimit(auth.getName(), tool);
        metrics.mcpToolCall(tool);
        audit.save(new AuditLog(incidentId, auth.getName(), "MCP_TOOL_CALL",
            tool + " via MCP by " + auth.getName() + " " + roles, Instant.now()));
        return auth.getName();
    }

    private void rateLimit(String actor, String tool) {
        long minute = Instant.now().getEpochSecond() / 60;
        long[] window = windows.computeIfAbsent(actor, k -> new long[] { minute });
        synchronized (window) {
            if (window[0] != minute) { window[0] = minute; counts.put(actor, new AtomicInteger()); }
        }
        int used = counts.computeIfAbsent(actor, k -> new AtomicInteger()).incrementAndGet();
        if (used > MAX_CALLS_PER_MINUTE)
            throw new IllegalStateException("MCP rate limit exceeded for " + actor
                + " (" + MAX_CALLS_PER_MINUTE + " tool calls/minute); retry shortly. Tool: " + tool);
    }

    private static UUID parseId(String raw, String field) {
        try { return UUID.fromString(raw == null ? "" : raw.trim()); }
        catch (Exception e) { throw new IllegalArgumentException(field + " must be a UUID"); }
    }
}
