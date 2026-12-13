package dev.saurabh.beacon;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
/** Phase 2: fallback triage, citations, RBAC, proposals + audit. No AI key in tests. */
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class TriageApiTest {
    @Autowired MockMvc mvc;
    private String ingestLatency() throws Exception {
        String body = mvc.perform(post("/api/alerts").with(httpBasic("responder","demo-responder"))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"title\":\"Checkout latency elevated triage\",\"source\":\"payments\","
                +"\"summary\":\"p95 checkout latency 2.4s, payment timeouts\",\"severity\":\"HIGH\","
                +"\"occurredAt\":\"2026-12-13T08:00:00Z\",\"externalId\":\"triage-1\"}"))
            .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        var m=java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
        if(!m.find()) throw new AssertionError(body); return m.group(1);
    }
    @Test void aiStatusIsHonestFallback() throws Exception {
        mvc.perform(get("/api/ai/status").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.providerConfigured").value(false))
            .andExpect(jsonPath("$.provider").value("local fallback (no AI provider configured)"));
    }
    @Test void runbookSearchRanksLatencyRunbookFirst() throws Exception {
        mvc.perform(get("/api/runbooks/search").param("q","checkout latency p95 payment timeout")
                .with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].runbookSlug").value("checkout-latency"))
            .andExpect(jsonPath("$[0].section").isNotEmpty())
            .andExpect(jsonPath("$[0].score").value(greaterThan(0.0)));
        mvc.perform(get("/api/runbooks").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(greaterThanOrEqualTo(6)));
    }
    @Test void viewerCannotRunTriageButCanReadHistory() throws Exception {
        String id=ingestLatency();
        mvc.perform(post("/api/incidents/"+id+"/triage").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/incidents/"+id+"/triage").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk());
    }
    @Test void triageCreatesCitationsProposalsAndAudit() throws Exception {
        String id=ingestLatency();
        mvc.perform(post("/api/incidents/"+id+"/triage").with(httpBasic("responder","demo-responder")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.provider").value("local fallback (no AI provider configured)"))
            .andExpect(jsonPath("$.summary").value(containsString("Checkout latency")))
            .andExpect(jsonPath("$.probableCause").value(containsString("Checkout latency runbook")))
            .andExpect(jsonPath("$.suggestedActions.length()").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.citations.length()").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.citations[0].runbookTitle").isNotEmpty());
        // suggested actions are PENDING proposals; audit records TRIAGE_CREATED
        mvc.perform(get("/api/incidents/"+id).with(httpBasic("admin","demo-admin")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.proposals[?(@.approvalState=='PENDING')]").isNotEmpty())
            .andExpect(jsonPath("$.audit[?(@.action=='TRIAGE_CREATED')]").isNotEmpty());
        mvc.perform(get("/api/incidents/"+id+"/triage").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(greaterThanOrEqualTo(1)));
    }
    @Test void searchValidation() throws Exception {
        mvc.perform(get("/api/runbooks/search").param("q","").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isBadRequest());
    }
}
