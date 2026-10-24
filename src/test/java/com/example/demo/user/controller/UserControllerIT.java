package com.example.demo.user.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import org.junit.jupiter.api.Test;

class UserControllerIT extends ApiIntegrationSupport {

    @Test
    void getUser_shouldReturnPublicProfileWithoutPrivateFields() throws Exception {
        Long owner = users.user();
        Long viewer = identities.user();

        mvc.perform(get("/api/users/{id}", owner).cookie(accessToken(viewer)))
            .andExpect(status().isOk())
            .andExpect(
                jsonPath("$.username").value(
                    jdbc.queryForObject(
                        "SELECT username FROM users WHERE id=?",
                        String.class,
                        owner
                    )
                )
            )
            .andExpect(jsonPath("$.*", hasSize(6)))
            .andExpect(jsonPath("$.email").doesNotExist())
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.phoneNumber").doesNotExist());
    }

    @Test
    void getUser_shouldReturnNotFound_whenUserDoesNotExist() throws Exception {
        Long viewer = identities.user();

        mvc.perform(get("/api/users/-1").cookie(accessToken(viewer)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.path").value("/api/users/-1"));
    }

    @Test
    void getUser_shouldReturnUnauthorized_whenCookieIsMissing() throws Exception {
        mvc.perform(get("/api/users/-1")).andExpect(status().isUnauthorized());
    }
}
