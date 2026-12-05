package ru.team1.text2sql.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.team1.text2sql.IntegrationTest;

class UserBlockingApiTest extends IntegrationTest {

    private static final String REASON = "{\"reason\":\"Компрометация учётных данных\"}";

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void securityAdminBlocksAndUnblocksEmployee() throws Exception {
        mvc.perform(get("/api/v1/me").with(token("suspect"))).andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/users/{login}/block", "suspect")
                        .with(token("admin1", "security_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REASON))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/me").with(token("suspect")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_BLOCKED"));
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM app.audit_event WHERE event_type = 'user_blocked' AND object_id = 'suspect'",
                        Integer.class))
                .isEqualTo(1);

        mvc.perform(delete("/api/v1/admin/users/{login}/block", "suspect").with(token("admin1", "security_admin")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me").with(token("suspect"))).andExpect(status().isOk());
    }

    @Test
    void employeeCannotBlock() throws Exception {
        mvc.perform(post("/api/v1/admin/users/{login}/block", "someone")
                        .with(token("employee1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REASON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void blockingUnknownLoginReturns404() throws Exception {
        mvc.perform(post("/api/v1/admin/users/{login}/block", "nobody")
                        .with(token("admin2", "security_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REASON))
                .andExpect(status().isNotFound());
    }

    @Test
    void applicationRoleCannotChangeAuditLog() {
        assertThatThrownBy(() -> jdbc.update("DELETE FROM app.audit_event")).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE app.audit_event SET outcome = 'failed'"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM app.audit_event_default"))
                .isInstanceOf(DataAccessException.class);
    }
}
