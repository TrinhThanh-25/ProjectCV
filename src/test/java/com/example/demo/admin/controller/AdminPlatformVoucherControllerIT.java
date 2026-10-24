package com.example.demo.admin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class AdminPlatformVoucherControllerIT extends ApiIntegrationSupport {

    @ParameterizedTest(name = "admin: {0} {1}")
    @CsvSource({
        "GET,/api/admin/platform-vouchers",
        "GET,/api/admin/platform-vouchers/-1",
        "POST,/api/admin/platform-vouchers",
        "PUT,/api/admin/platform-vouchers/-1",
        "DELETE,/api/admin/platform-vouchers/-1",
    })
    void adminEndpoint_shouldReturnNotImplementedWithoutWritingVouchers_whenCallerIsAdmin(
        String method,
        String path
    ) throws Exception {
        Long admin = identities.admin();

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), path))
                .cookie(accessToken(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "Discount")))
        ).andExpect(status().isNotImplemented());

        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM platform_vouchers", Integer.class)
        ).isZero();
    }

    @ParameterizedTest(name = "user: {0} {1}")
    @CsvSource({
        "GET,/api/admin/platform-vouchers",
        "GET,/api/admin/platform-vouchers/-1",
        "POST,/api/admin/platform-vouchers",
        "PUT,/api/admin/platform-vouchers/-1",
        "DELETE,/api/admin/platform-vouchers/-1",
    })
    void adminEndpoint_shouldReturnForbidden_whenCallerHasNoAdminRole(String method, String path)
        throws Exception {
        Long user = identities.user();

        mvc.perform(
            withCsrf(request(HttpMethod.valueOf(method), path))
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "Discount")))
        ).andExpect(status().isForbidden());
    }

    @Test
    void createPlatformVoucher_shouldRequireCsrfEvenForAdmin() throws Exception {
        Long admin = identities.admin();

        mvc.perform(
            post("/api/admin/platform-vouchers")
                .cookie(accessToken(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("title", "Discount")))
        ).andExpect(status().isForbidden());
    }
}
