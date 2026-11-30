package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import com.trinhthanh.marketplace.user.internal.integration.GoogleIdTokenVerifier;
import com.trinhthanh.marketplace.user.internal.integration.JwksGoogleIdTokenVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Google's signing keys cannot be fetched (google-sign-in, issue 04). The key source is the only thing replaced: it is
 * pointed at an address nothing listens on, so the real decoder fails to fetch and nothing is cached.
 */
@IntegrationTest
@AutoConfigureMockMvc
@Import(GoogleKeysUnavailableIT.UnreachableKeys.class)
class GoogleKeysUnavailableIT {

    /** The real verifier, with its key source swapped for an address nothing listens on. */
    @TestConfiguration(proxyBeanMethods = false)
    static class UnreachableKeys {

        @Bean
        @Primary
        GoogleIdTokenVerifier unreachableGoogleKeys() {
            return new JwksGoogleIdTokenVerifier(
                    "http://127.0.0.1:1/certs", java.time.Duration.ofSeconds(1), java.time.Duration.ofSeconds(1));
        }
    }

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    GoogleKeysUnavailableIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName(
            "With Google's keys unreachable, sign-in is 503 USER_GOOGLE_UNAVAILABLE, creates nothing, and password login works")
    void unavailable() throws Exception {
        // given a User who signs in with a password
        String password = AuthSupport.PASSWORD;
        String passwordEmail = AuthSupport.newEmail();
        AuthSupport.register(mvc, passwordEmail, true);
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();

        // when Google sign-in is tried
        mvc.perform(AuthSupport.client(post("/api/v1/auth/google"), true)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"%s"}""".formatted(token.build())))
                // then it is a clear 503, not a 401
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("USER_GOOGLE_UNAVAILABLE"));

        // and no User or Session came from it
        Integer users = jdbc.queryForObject(
                "select count(*) from identity.users where email = ?", Integer.class, token.email());
        assertThat(users).isZero();

        // and password login still works
        mvc.perform(AuthSupport.loginRequest(passwordEmail, password, true)).andExpect(status().isOk());
    }
}
