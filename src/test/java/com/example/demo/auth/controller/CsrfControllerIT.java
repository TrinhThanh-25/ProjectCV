package com.example.demo.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

class CsrfControllerIT extends ApiIntegrationSupport {

    @Test
    void getCsrfToken_shouldIssueCookieAndTokenWithoutAuthentication() throws Exception {
        mvc.perform(get("/api/csrf").cookie(new Cookie("access_token", "stale-token")))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(cookie().exists("XSRF-TOKEN"))
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
            .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void getCsrfToken_shouldProvideTokenAcceptedByProtectedMutation() throws Exception {
        MockHttpServletResponse response = mvc
            .perform(get("/api/csrf"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
        JsonNode token = objectMapper.readTree(response.getContentAsString());

        mvc.perform(
            post("/api/auth/logout")
                .cookie(response.getCookie("XSRF-TOKEN"))
                .header(token.get("headerName").asText(), token.get("token").asText())
        ).andExpect(status().isNoContent());
    }

    @Test
    void getCsrfToken_shouldRejectMutation_whenHeaderDoesNotMatchCookie() throws Exception {
        mvc.perform(
            post("/api/auth/logout")
                .cookie(new Cookie("XSRF-TOKEN", "expected"))
                .header("X-XSRF-TOKEN", "different")
        ).andExpect(status().isForbidden());
    }
}
