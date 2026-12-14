package ru.team1.text2sql.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.team1.text2sql.IntegrationTest;

class CurrentUserApiTest extends IntegrationTest {

    @Test
    void returnsProfileAndRolesFromToken() throws Exception {
        mvc.perform(get("/api/v1/me").with(token("petrov", "security_admin", "offline_access")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("petrov"))
                .andExpect(jsonPath("$.fullName").value("Сотрудник petrov"))
                .andExpect(jsonPath("$.department").value("IT"))
                .andExpect(jsonPath("$.grade").value(5))
                .andExpect(jsonPath("$.roles.length()").value(2))
                .andExpect(jsonPath("$.roles[0]").value("employee"))
                .andExpect(jsonPath("$.roles[1]").value("security_admin"));
    }

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void servesSwaggerUiAndContractWithoutToken() throws Exception {
        mvc.perform(get("/openapi/backend-api.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Text-to-SQL Backend API")));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void operationsWithoutImplementationReturnNotImplemented() throws Exception {
        mvc.perform(get("/api/v1/catalog/tables").with(token("sidorov"))).andExpect(status().isNotImplemented());
    }
}
