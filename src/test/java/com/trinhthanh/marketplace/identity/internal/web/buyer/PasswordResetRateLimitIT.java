package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The limits on Password reset (email-verification-and-reset, ticket 04), lowered to 2. Each test uses its own client
 * address, because buckets live as long as the application context.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.password-reset-ip.requests=2",
            "marketplace.rate-limit.limits.password-reset-account.requests=2",
            "marketplace.rate-limit.limits.password-reset-submit-ip.requests=2"
        })
class PasswordResetRateLimitIT {

    private final MockMvc mvc;

    PasswordResetRateLimitIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder request, String address) {
        return request.with(r -> {
            r.setRemoteAddr(address);
            return r;
        });
    }

    @Test
    @DisplayName("A request is limited per client IP, whatever the email: 429 RATE_LIMITED with Retry-After")
    void requestPerIp() throws Exception {
        // given
        String address = "203.0.113.31";

        // when / then
        mvc.perform(from(AuthSupport.resetRequest(AuthSupport.newEmail()), address))
                .andExpect(status().isAccepted());
        mvc.perform(from(AuthSupport.resetRequest(AuthSupport.newEmail()), address))
                .andExpect(status().isAccepted());
        mvc.perform(from(AuthSupport.resetRequest(AuthSupport.newEmail()), address))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("A request is limited per email even when the email is not registered")
    void requestPerEmail() throws Exception {
        // given an email nobody registered
        String unknown = AuthSupport.newEmail();

        // when / then
        mvc.perform(from(AuthSupport.resetRequest(unknown), "203.0.113.41")).andExpect(status().isAccepted());
        mvc.perform(from(AuthSupport.resetRequest(unknown), "203.0.113.42")).andExpect(status().isAccepted());
        mvc.perform(from(AuthSupport.resetRequest(unknown), "203.0.113.43"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Submitting a token is limited per client IP")
    void submitPerIp() throws Exception {
        // given
        String address = "203.0.113.51";

        // when / then
        mvc.perform(from(AuthSupport.resetSubmit("guess-one", "a brand new passphrase"), address))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(from(AuthSupport.resetSubmit("guess-two", "a brand new passphrase"), address))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(from(AuthSupport.resetSubmit("guess-three", "a brand new passphrase"), address))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }
}
