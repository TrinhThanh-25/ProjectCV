package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The Google sign-in rate limit (google-sign-in, issue 04). The size below is set by configuration, which is itself
 * what is tested. Each test uses its own client address, because the buckets live as long as the application context.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "marketplace.rate-limit.limits.google-ip.requests=2")
class GoogleRateLimitIT {

    private final MockMvc mvc;

    GoogleRateLimitIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder google(String idToken, String address) {
        return AuthSupport.client(post("/api/v1/auth/google"), true)
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"idToken":"%s"}""".formatted(idToken));
    }

    @Test
    @DisplayName("Past the per-IP limit, the next call is 429 RATE_LIMITED with Retry-After, even after bad tokens")
    void limitedPerIpEvenForBadTokens() throws Exception {
        // given two calls with forged tokens use the allowance, each refused as an invalid token
        String address = "198.51.100.10";
        String forged = TestGoogleIdToken.token().signedByOtherKey().build();
        for (int i = 0; i < 2; i++) {
            mvc.perform(google(forged, address))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("IDENTITY_GOOGLE_TOKEN_INVALID"));
        }

        // when / then even a valid token is now refused before it is read, and the problem says when to retry
        mvc.perform(google(TestGoogleIdToken.token().build(), address))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("The limit is per client IP: another address is not affected")
    void otherAddressNotAffected() throws Exception {
        // given
        String forged = TestGoogleIdToken.token().signedByOtherKey().build();
        for (int i = 0; i < 2; i++) {
            mvc.perform(google(forged, "198.51.100.20")).andExpect(status().isUnauthorized());
        }
        mvc.perform(google(forged, "198.51.100.20")).andExpect(status().isTooManyRequests());

        // when / then
        mvc.perform(google(forged, "198.51.100.21")).andExpect(status().isUnauthorized());
    }
}
