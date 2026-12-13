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
/** Phase 4: metrics security, business counters, correlation id, headers. */
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ObservabilityTest {
    @Autowired MockMvc mvc;

    @Test void prometheusIsAdminOnlyAndHealthStaysPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/actuator/prometheus").with(httpBasic("admin","demo-admin")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("beacon_alerts_ingested_total")));
    }

    @Test void businessCountersIncrementAndSummaryIsViewerReadable() throws Exception {
        String alert = "{\"title\":\"Observability storm\",\"source\":\"obs-test\","
            +"\"summary\":\"counter check\",\"severity\":\"HIGH\","
            +"\"occurredAt\":\"2026-12-13T08:00:00Z\",\"externalId\":\"obs-1\"}";
        mvc.perform(post("/api/alerts").with(httpBasic("responder","demo-responder"))
            .contentType(MediaType.APPLICATION_JSON).content(alert))
            .andExpect(status().isAccepted());
        // duplicate externalId -> duplicate outcome, still counted
        mvc.perform(post("/api/alerts").with(httpBasic("responder","demo-responder"))
            .contentType(MediaType.APPLICATION_JSON).content(alert))
            .andExpect(status().isAccepted());
        mvc.perform(get("/api/observability/summary").with(httpBasic("viewer","demo-viewer")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value("1.0.0"))
            .andExpect(jsonPath("$.provider").value(containsString("local fallback")))
            .andExpect(jsonPath("$.counters['beacon.alerts.ingested']").value(greaterThanOrEqualTo(2)))
            .andExpect(jsonPath("$.counters['beacon.incidents.created']").value(greaterThanOrEqualTo(1)));
        mvc.perform(get("/api/observability/summary")).andExpect(status().isUnauthorized());
    }

    @Test void correlationIdEchoedAndSecurityHeadersPresent() throws Exception {
        mvc.perform(get("/actuator/health").header("X-Correlation-Id","test-corr-123"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Correlation-Id","test-corr-123"))
            .andExpect(header().string("X-Frame-Options","DENY"))
            .andExpect(header().string("X-Content-Type-Options","nosniff"));
        // generated when absent / unsafe
        mvc.perform(get("/actuator/health"))
            .andExpect(header().exists("X-Correlation-Id"));
        mvc.perform(get("/actuator/health").header("X-Correlation-Id","bad id with spaces!"))
            .andExpect(header().string("X-Correlation-Id",not("bad id with spaces!")));
    }
}
