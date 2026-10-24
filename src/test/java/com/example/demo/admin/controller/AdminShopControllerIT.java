package com.example.demo.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;

class AdminShopControllerIT extends ApiIntegrationSupport {

    @ParameterizedTest(name = "admin: {0} {1}")
    @CsvSource({
        "GET,/api/admin/shops",
        "GET,/api/admin/shops/-1",
        "PUT,/api/admin/shops/-1/status/CLOSED",
    })
    void adminEndpoint_shouldReturnNotImplementedWithoutWritingShops_whenCallerIsAdmin(
        String method,
        String path
    ) throws Exception {
        Long admin = identities.admin();

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), path)).cookie(accessToken(admin))
        ).andExpect(status().isNotImplemented());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shops", Integer.class)).isZero();
    }

    @ParameterizedTest(name = "user: {0} {1}")
    @CsvSource({
        "GET,/api/admin/shops",
        "GET,/api/admin/shops/-1",
        "PUT,/api/admin/shops/-1/status/CLOSED",
    })
    void adminEndpoint_shouldReturnForbidden_whenCallerHasNoAdminRole(String method, String path)
        throws Exception {
        Long user = identities.user();

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), path)).cookie(accessToken(user))
        ).andExpect(status().isForbidden());
    }

    @Test
    void updateShopStatus_shouldRequireCsrfEvenForAdmin() throws Exception {
        Long admin = identities.admin();

        mvc.perform(put("/api/admin/shops/-1/status/CLOSED").cookie(accessToken(admin))).andExpect(
            status().isForbidden()
        );
    }
}
