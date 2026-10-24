package com.example.demo.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;

class AdminUserControllerIT extends ApiIntegrationSupport {

    @ParameterizedTest(name = "admin: {0} {1}")
    @CsvSource({
        "GET,/api/admin/users",
        "GET,/api/admin/users/-1",
        "GET,/api/admin/users/-1/roles",
        "POST,/api/admin/users/-1/roles/USER",
        "DELETE,/api/admin/users/-1/roles/USER",
        "PUT,/api/admin/users/-1/status/INACTIVE",
    })
    void adminEndpoint_shouldReturnNotImplementedWithoutChangingUsers_whenCallerIsAdmin(
        String method,
        String path
    ) throws Exception {
        Long admin = identities.admin();

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), path)).cookie(accessToken(admin))
        ).andExpect(status().isNotImplemented());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
        assertThat(
            jdbc.queryForObject("SELECT account_status FROM users WHERE id=?", String.class, admin)
        ).isEqualTo("ACTIVE");
    }

    @ParameterizedTest(name = "user: {0} {1}")
    @CsvSource({
        "GET,/api/admin/users",
        "GET,/api/admin/users/-1",
        "GET,/api/admin/users/-1/roles",
        "POST,/api/admin/users/-1/roles/USER",
        "DELETE,/api/admin/users/-1/roles/USER",
        "PUT,/api/admin/users/-1/status/INACTIVE",
    })
    void adminEndpoint_shouldReturnForbidden_whenCallerHasNoAdminRole(String method, String path)
        throws Exception {
        Long user = identities.user();

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), path)).cookie(accessToken(user))
        ).andExpect(status().isForbidden());
    }

    @Test
    void assignRole_shouldRequireCsrfEvenForAdmin() throws Exception {
        Long admin = identities.admin();

        mvc.perform(post("/api/admin/users/-1/roles/USER").cookie(accessToken(admin))).andExpect(
            status().isForbidden()
        );
    }
}
