package dev.saurabh.beacon;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class IncidentApiTest {
    @Autowired MockMvc mvc;
    private String alert(String ext) {
        return "{\"title\":\"Checkout latency elevated\",\"source\":\"payments\",\"summary\":\"p95 2.4s\","
            +"\"severity\":\"HIGH\",\"occurredAt\":\"2026-12-13T08:00:00Z\",\"externalId\":\""+ext+"\"}";
    }
    @Test void unauthenticatedIsRejected() throws Exception {
        mvc.perform(get("/api/incidents")).andExpect(status().isUnauthorized());
    }
    @Test void viewerCannotIngestOrReview() throws Exception {
        mvc.perform(post("/api/alerts").with(httpBasic("viewer","demo-viewer"))
            .contentType(MediaType.APPLICATION_JSON).content(alert("t-viewer")))
            .andExpect(status().isForbidden());
    }
    @Test void webhookIngestCorrelatesAndIsIdempotent() throws Exception {
        String first = mvc.perform(post("/api/alerts").header("X-Webhook-Token","test-webhook-token")
            .contentType(MediaType.APPLICATION_JSON).content(alert("t-1")))
            .andExpect(status().isAccepted()).andExpect(jsonPath("$.evidenceCount").value(1))
            .andReturn().getResponse().getContentAsString();
        String id = extractId(first);
        // retry same externalId: no duplicate evidence
        mvc.perform(post("/api/alerts").header("X-Webhook-Token","test-webhook-token")
            .contentType(MediaType.APPLICATION_JSON).content(alert("t-1")))
            .andExpect(status().isAccepted()).andExpect(jsonPath("$.evidenceCount").value(1));
        // new alert same source+title correlates into same incident
        mvc.perform(post("/api/alerts").header("X-Webhook-Token","test-webhook-token")
            .contentType(MediaType.APPLICATION_JSON).content(alert("t-2")))
            .andExpect(status().isAccepted()).andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.evidenceCount").value(2));
        mvc.perform(get("/api/incidents/"+id).with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.evidence.length()").value(2))
            .andExpect(jsonPath("$.audit.length()").value(2));
    }
    @Test void proposalReviewRequiresAdminAndAudits() throws Exception {
        String created = mvc.perform(post("/api/alerts").with(httpBasic("responder","demo-responder"))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"title\":\"Disk full\",\"source\":\"infra\",\"summary\":\"87%\",\"severity\":\"MEDIUM\",\"occurredAt\":\"2026-12-13T08:00:00Z\",\"externalId\":\"t-3\"}"))
            .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String incidentId = extractId(created);
        String proposal = mvc.perform(post("/api/incidents/"+incidentId+"/proposals")
            .with(httpBasic("responder","demo-responder")).contentType(MediaType.APPLICATION_JSON)
            .content("{\"action\":\"Rotate logs\",\"rationale\":\"Safe and reversible\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.approvalState").value("PENDING"))
            .andReturn().getResponse().getContentAsString();
        String proposalId = extractId(proposal);
        mvc.perform(post("/api/proposals/"+proposalId+"/review")
            .with(httpBasic("responder","demo-responder")).contentType(MediaType.APPLICATION_JSON)
            .content("{\"approve\":true}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/proposals/"+proposalId+"/review")
            .with(httpBasic("admin","demo-admin")).contentType(MediaType.APPLICATION_JSON)
            .content("{\"approve\":true}")).andExpect(status().isOk())
            .andExpect(jsonPath("$.approvalState").value("APPROVED"))
            .andExpect(jsonPath("$.reviewedBy").value("admin"));
        // second review conflicts
        mvc.perform(post("/api/proposals/"+proposalId+"/review")
            .with(httpBasic("admin","demo-admin")).contentType(MediaType.APPLICATION_JSON)
            .content("{\"approve\":false}")).andExpect(status().isConflict());
        mvc.perform(patch("/api/incidents/"+incidentId+"/status")
            .with(httpBasic("responder","demo-responder")).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"ACKNOWLEDGED\"}")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
    }
    private static String extractId(String json){
        var m=java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        if(!m.find()) throw new AssertionError("no id in "+json); return m.group(1);
    }
    @Test void listIsPaginatedAndCapped() throws Exception {
        mvc.perform(post("/api/alerts").header("X-Webhook-Token","test-webhook-token")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"title\":\"Pagination probe\",\"source\":\"probe\",\"summary\":\"x\",\"severity\":\"LOW\",\"occurredAt\":\"2026-12-13T08:00:00Z\",\"externalId\":\"t-page-1\"}"))
            .andExpect(status().isAccepted());
        // size=1 returns exactly one row, with its evidence count filled in
        mvc.perform(get("/api/incidents?page=0&size=1").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].evidenceCount").isNumber());
        // oversized size is clamped, not an error; no params still works (old clients)
        mvc.perform(get("/api/incidents?size=100000").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk());
        mvc.perform(get("/api/incidents").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk());
    }
    @Test void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
