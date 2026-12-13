package dev.saurabh.beacon;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
/**
 * Phase 3: MCP Streamable HTTP at /mcp. Unauthenticated rejected, tools listed,
 * read tools work for VIEWER, propose_action creates a PENDING proposal + audit,
 * VIEWER cannot approve, ADMIN review records the decision (never executes).
 */
@SpringBootTest(properties = "beacon.mcp-token=test-mcp-token")
@AutoConfigureMockMvc @ActiveProfiles("test")
class McpServerTest {
    @Autowired MockMvc mvc;
    private static final String INIT = """
        {"jsonrpc":"2.0","id":1,"method":"initialize","params":{
          "protocolVersion":"2025-03-26","capabilities":{},
          "clientInfo":{"name":"beacon-test","version":"1.0"}}}""";

    /** Initialize an MCP session as the given basic user; returns the session id (may be null). */
    private String initSession(String user, String pass) throws Exception {
        MvcResult r = mvc.perform(post("/mcp").with(httpBasic(user, pass))
                .contentType(MediaType.APPLICATION_JSON)
                .header("Accept", "application/json, text/event-stream").content(INIT))
            .andExpect(status().isOk()).andReturn();
        String session = r.getResponse().getHeader("Mcp-Session-Id");
        String body = r.getResponse().getContentAsString();
        assertTrue(body.contains("beacon-incident-mcp"), body);
        // notifications/initialized completes the handshake
        mvc.perform(mcp(user, pass, session,
            "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
            .andExpect(status().is2xxSuccessful());
        return session;
    }
    private MockHttpServletRequestBuilder mcp(String user, String pass, String session, String body) {
        var b = post("/mcp").contentType(MediaType.APPLICATION_JSON)
            .header("Accept", "application/json, text/event-stream").content(body);
        if (user != null) b = b.with(httpBasic(user, pass));
        if (session != null) b = b.header("Mcp-Session-Id", session);
        return b;
    }
    private String callTool(String user, String pass, String session, String tool, String args) throws Exception {
        return mvc.perform(mcp(user, pass, session,
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\""
                + tool + "\",\"arguments\":" + args + "}}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
    private String ingest() throws Exception {
        String body = mvc.perform(post("/api/alerts").with(httpBasic("responder", "demo-responder"))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"title\":\"MCP test latency incident\",\"source\":\"payments\","
                + "\"summary\":\"p95 latency high\",\"severity\":\"HIGH\","
                + "\"occurredAt\":\"2026-12-13T08:00:00Z\",\"externalId\":\"mcp-1\"}"))
            .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        var m = java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
        if (!m.find()) throw new AssertionError(body); return m.group(1);
    }

    @Test void unauthenticatedMcpRejected() throws Exception {
        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                .header("Accept", "application/json, text/event-stream").content(INIT))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/mcp").header("Authorization", "Bearer wrong-token")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Accept", "application/json, text/event-stream").content(INIT))
            .andExpect(status().isUnauthorized());
    }

    @Test void toolsListedAndReadToolWorksForViewer() throws Exception {
        String session = initSession("viewer", "demo-viewer");
        String tools = mvc.perform(mcp("viewer", "demo-viewer", session,
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (String name : new String[] {"list_incidents", "get_incident", "search_runbooks",
                "get_triage", "ai_status", "run_triage", "propose_action", "review_proposal"})
            assertTrue(tools.contains(name), name + " missing from tools/list: " + tools);
        String id = ingest();
        String list = callTool("viewer", "demo-viewer", session, "list_incidents", "{\"limit\":5}");
        assertTrue(list.contains("MCP test latency incident"), list);
        String status = callTool("viewer", "demo-viewer", session, "ai_status", "{}");
        assertTrue(status.contains("local fallback"), status);
        String detail = callTool("viewer", "demo-viewer", session, "get_incident",
            "{\"incidentId\":\"" + id + "\"}");
        assertTrue(detail.contains("MCP_TOOL_CALL"), detail); // reads are audit-logged
    }

    @Test void proposeCreatesPendingProposalAndViewerCannotApprove() throws Exception {
        String id = ingest();
        // VIEWER cannot propose
        String viewerSession = initSession("viewer", "demo-viewer");
        String denied = callTool("viewer", "demo-viewer", viewerSession, "propose_action",
            "{\"incidentId\":\"" + id + "\",\"action\":\"Scale replicas\",\"rationale\":\"capacity\"}");
        assertTrue(denied.contains("RESPONDER") || denied.contains("isError"), denied);
        // Bearer MCP service token (RESPONDER) can propose -> PENDING only
        MvcResult init = mvc.perform(post("/mcp").header("Authorization", "Bearer test-mcp-token")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Accept", "application/json, text/event-stream").content(INIT))
            .andExpect(status().isOk()).andReturn();
        String svcSession = init.getResponse().getHeader("Mcp-Session-Id");
        var svc = post("/mcp").header("Authorization", "Bearer test-mcp-token")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", "application/json, text/event-stream");
        if (svcSession != null) svc = svc.header("Mcp-Session-Id", svcSession);
        mvc.perform(svc.content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
            .andExpect(status().is2xxSuccessful());
        var svc2 = post("/mcp").header("Authorization", "Bearer test-mcp-token")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Accept", "application/json, text/event-stream");
        if (svcSession != null) svc2 = svc2.header("Mcp-Session-Id", svcSession);
        String proposed = mvc.perform(svc2.content(
                "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"propose_action\","
                + "\"arguments\":{\"incidentId\":\"" + id + "\",\"action\":\"Scale checkout replicas\","
                + "\"rationale\":\"Capacity-bound latency, reversible\"}}}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(proposed.contains("PENDING"), proposed);
        var pm = java.util.regex.Pattern.compile("\\\\?\"id\\\\?\"\\s*:\\s*\\\\?\"([0-9a-f-]{36})")
            .matcher(proposed);
        assertTrue(pm.find(), proposed);
        String proposalId = pm.group(1);
        // VIEWER and the service token cannot approve; ADMIN can (records decision only)
        String viewerReview = callTool("viewer", "demo-viewer", viewerSession, "review_proposal",
            "{\"proposalId\":\"" + proposalId + "\",\"approve\":true}");
        assertTrue(viewerReview.contains("ADMIN") || viewerReview.contains("isError"), viewerReview);
        String adminSession = initSession("admin", "demo-admin");
        String approved = callTool("admin", "demo-admin", adminSession, "review_proposal",
            "{\"proposalId\":\"" + proposalId + "\",\"approve\":true}");
        assertTrue(approved.contains("APPROVED"), approved);
        // audit trail shows MCP calls + proposal lifecycle
        mvc.perform(get("/api/incidents/" + id).with(httpBasic("admin", "demo-admin")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.audit[?(@.action=='MCP_TOOL_CALL')]").isNotEmpty())
            .andExpect(jsonPath("$.audit[?(@.action=='PROPOSAL_CREATED')]").isNotEmpty())
            .andExpect(jsonPath("$.audit[?(@.action=='PROPOSAL_APPROVED')]").isNotEmpty());
    }
}
