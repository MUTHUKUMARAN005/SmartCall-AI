package in.finequs.smartcall;

import java.util.*;
import java.util.stream.LongStream;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SmartCallTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    static List<Long> original;

    List<Long> ids() { return db.queryForList("select id from lead order by id", Long.class); }

    @Test @Order(1)
    void access() throws Exception {
        mvc.perform(get("/")).andExpect(redirectedUrl("/signin"));
        mvc.perform(get("/api/leads")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/ai/suggest").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/login").with(csrf()).param("pin","bad"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/login").with(csrf()).param("pin","123456"))
            .andExpect(status().isNoContent());
    }

    @Test @Order(1)
    void sessionAndExpiry() throws Exception {
        mvc.perform(get("/app")).andExpect(redirectedUrl("/signin"));
        mvc.perform(get("/api/csrf")).andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
            .andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post("/api/login")).andExpect(status().isForbidden());
        var session = new org.springframework.mock.web.MockHttpSession();
        String oldId = session.getId();
        mvc.perform(post("/api/login").session(session).with(csrf()).param("pin","123456"))
            .andExpect(status().isNoContent());
        assertThat(session.getId()).isNotEqualTo(oldId);
        mvc.perform(get("/api/session").session(session)).andExpect(jsonPath("$.authenticated").value(true))
            .andExpect(header().string("Cache-Control",org.hamcrest.Matchers.containsString("no-store")));
        mvc.perform(post("/api/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/session").cookie(new jakarta.servlet.http.Cookie("JSESSIONID",oldId)))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").exists());
    }

    @Test @Order(1)
    void throttle() throws Exception {
        for(int i=0;i<6;i++) mvc.perform(post("/api/login").with(csrf()).param("pin","bad")
            .with(req->{req.setRemoteAddr("192.0.2.7"); return req;})).andExpect(status().is(i<5?401:429));
    }

    @Test @Order(2) @WithMockUser
    void fresh() throws Exception {
        original = ids();
        assertThat(original).containsExactlyElementsOf(LongStream.rangeClosed(1,32).boxed().toList());
        assertThat(db.queryForObject("select count(*) from lead where masked_phone like '******____'",Integer.class)).isEqualTo(32);
        mvc.perform(get("/api/leads")).andExpect(jsonPath("$.recommendedId").value(1))
            .andExpect(jsonPath("$.leads[0].id").value(1))
            .andExpect(jsonPath("$.leads[1].id").value(2)).andExpect(jsonPath("$.leads[2].id").value(6))
            .andExpect(jsonPath("$.leads[4].id").value(10)).andExpect(jsonPath("$.leads[5].id").value(11))
            .andExpect(jsonPath("$.leads[29].bucket").value("SCHEDULED"))
            .andExpect(jsonPath("$.leads[30].bucket").value("EXCLUDED"));
        mvc.perform(get("/api/leads/1")).andExpect(jsonPath("$.history.length()").value(2));
        mvc.perform(get("/api/leads/999")).andExpect(status().isNotFound());
    }

    String payload(String outcome) {
        return """
            {"requestId":"%s","version":0,"rawNotes":"  Keep this wording  ","outcome":"%s"}
            """.formatted(UUID.randomUUID(),outcome);
    }

    @Test @Order(3) @WithMockUser
    void guards() throws Exception {
        mvc.perform(post("/api/leads/1/calls")).andExpect(status().isForbidden());
        for (int id : List.of(4,5)) mvc.perform(post("/api/leads/"+id+"/calls").with(csrf())
            .contentType("application/json").content(payload("ANSWERED"))).andExpect(status().isConflict());
        mvc.perform(post("/api/leads/1/calls").with(csrf()).contentType("application/json")
            .content(payload("CALL_BACK"))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/ai/suggest").with(csrf()).contentType("application/json")
            .content("{\"rawNotes\":\"test\"}")).andExpect(status().isServiceUnavailable());
    }

    @Test @Order(3) @WithMockUser
    void staleVersionAndInvalidDate() throws Exception {
        mvc.perform(post("/api/leads/10/calls").with(csrf()).contentType("application/json")
            .content(payload("ANSWERED").replace("\"version\":0","\"version\":7"))).andExpect(status().isConflict());
        mvc.perform(post("/api/leads/10/calls").with(csrf()).contentType("application/json")
            .content(payload("CALL_BACK").replace("}",",\"followUpAt\":\"2000-01-01T00:00:00Z\"}")))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/leads/10/calls")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test @Order(3) @WithMockUser
    void activeOutcomesAndConflict() throws Exception {
        var path = "/api/leads/2/calls";
        String clear = payload("ANSWERED");
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(clear))
            .andExpect(jsonPath("$.lead.followUpAt").isEmpty()).andExpect(jsonPath("$.lead.version").value(1))
            .andExpect(jsonPath("$.callId").isNumber());
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(clear.replace("Keep","Edit")))
            .andExpect(status().isConflict());
        String schedule = payload("CALL_BACK").replace("\"version\":0","\"version\":1")
            .replace("}",",\"followUpAt\":\"2099-12-22T11:00:00+05:30\"}");
        mvc.perform(post(path).with(csrf()).contentType("application/json").content(schedule))
            .andExpect(jsonPath("$.lead.bucket").value("SCHEDULED"));
        mvc.perform(post("/api/leads/6/calls").with(csrf()).contentType("application/json")
            .content(payload("NO_ANSWER").replace("  Keep this wording  ","")))
            .andExpect(jsonPath("$.lead.interest").value("HOT")).andExpect(jsonPath("$.lead.score").value(20));
    }

    @Test @Order(3) @WithMockUser
    void optOutOverrides() throws Exception {
        mvc.perform(post("/api/leads/7/calls").with(csrf()).contentType("application/json")
            .content(payload("CALL_BACK").replace("}",",\"optedOut\":true,\"interest\":\"HOT\",\"nextAction\":\"Call\"}")))
            .andExpect(jsonPath("$.lead.bucket").value("EXCLUDED")).andExpect(jsonPath("$.lead.interest").isEmpty());
        mvc.perform(get("/api/leads/7")).andExpect(jsonPath("$.history[0].nextAction").isEmpty());
    }

    @Test @Order(3) @WithMockUser
    void rolledBackWrite() {
        db.execute("alter table call_log add constraint test_block check (lead_id <> 24)");
        try {
            mvc.perform(post("/api/leads/24/calls").with(csrf()).contentType("application/json")
                .content(payload("ANSWERED"))).andExpect(status().isConflict());
            mvc.perform(get("/api/leads/24")).andExpect(jsonPath("$.history").isEmpty())
                .andExpect(jsonPath("$.lead.version").value(0)).andExpect(jsonPath("$.lead.status").value("NEW"));
        } catch (Exception ex) { throw new AssertionError(ex); }
        finally { db.execute("alter table call_log drop constraint test_block"); }
    }

    @Test @Order(4) @WithMockUser @DirtiesContext
    void saveAndRetry() throws Exception {
        String body = payload("NOT_INTERESTED");
        for (int i=0;i<2;i++) mvc.perform(post("/api/leads/1/calls").with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isOk());
    }

    @Test @Order(5) @WithMockUser
    void afterRestart() throws Exception {
        assertThat(ids()).hasSize(32).isEqualTo(original);
        assertThat(db.queryForObject("select count(*) from flyway_schema_history where success",Integer.class)).isEqualTo(3);
        mvc.perform(get("/api/leads/1/calls")).andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].rawNotes").value("  Keep this wording  "))
            .andExpect(jsonPath("$[0].outcome").value("NOT_INTERESTED"));
        mvc.perform(post("/api/leads/1/calls").with(csrf()).contentType("application/json")
            .content(payload("ANSWERED").replace("\"version\":0","\"version\":1"))).andExpect(status().isConflict());
    }
}
