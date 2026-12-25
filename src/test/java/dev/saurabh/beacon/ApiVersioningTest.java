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
/** API versioning: /api/v1 is canonical; unversioned /api stays as a backward-compatible alias. */
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ApiVersioningTest {
    @Autowired MockMvc mvc;
    private String alert(String ext) {
        return "{\"title\":\"Versioning probe\",\"source\":\"payments\",\"summary\":\"v1 check\","
            +"\"severity\":\"HIGH\",\"occurredAt\":\"2026-12-25T08:00:00Z\",\"externalId\":\""+ext+"\"}";
    }
    @Test void v1RoutesWork() throws Exception {
        mvc.perform(get("/api/v1/incidents").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk());
        mvc.perform(get("/api/v1/ai/status").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk());
        mvc.perform(get("/api/v1/observability/summary").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk());
        mvc.perform(post("/api/v1/alerts").header("X-Webhook-Token","test-webhook-token")
            .contentType(MediaType.APPLICATION_JSON).content(alert("v1-1")))
            .andExpect(status().isAccepted());
    }
    @Test void legacyUnversionedRoutesStillWork() throws Exception {
        mvc.perform(get("/api/incidents").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk());
        mvc.perform(post("/api/alerts").header("X-Webhook-Token","test-webhook-token")
            .contentType(MediaType.APPLICATION_JSON).content(alert("legacy-1")))
            .andExpect(status().isAccepted());
    }
    @Test void v1KeepsRoleRules() throws Exception {
        mvc.perform(get("/api/v1/incidents")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/alerts").with(httpBasic("viewer","demo-viewer"))
            .contentType(MediaType.APPLICATION_JSON).content(alert("v1-viewer")))
            .andExpect(status().isForbidden());
    }
}
