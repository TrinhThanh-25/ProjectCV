package com.example.demo.auth.controller;

import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ControllerTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.test.context.TestSecurityContextHolder;

@WebMvcTest(CsrfController.class)
class CsrfControllerTest extends ControllerTestSupport {

    @Test
    void getCsrfToken_shouldIssueTokenWithoutAuthenticationAndPreventCaching() throws Exception {
        TestSecurityContextHolder.clearContext();
        mvc.perform(get("/api/csrf").cookie(new Cookie("access_token", "expired-token")))
            .andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.token", not(emptyString())))
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
            .andExpect(jsonPath("$.parameterName").value("_csrf"))
            .andExpect(cookie().exists("XSRF-TOKEN"));
    }
}
