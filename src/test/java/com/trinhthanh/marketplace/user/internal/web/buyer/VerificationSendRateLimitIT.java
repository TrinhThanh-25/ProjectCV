package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The limits on sending Verification codes, hourly sizes (email-verification-and-reset, ticket 03). The per-minute
 * limit is tested in {@link VerificationSendMinuteLimitIT}. Each test uses its own client address.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.verification-send-user-hour.requests=2",
            "marketplace.rate-limit.limits.verification-send-ip.requests=2"
        })
class VerificationSendRateLimitIT {

    private final MockMvc mvc;

    VerificationSendRateLimitIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder requestCode(Tokens caller, String address) {
        return post("/api/v1/me/email-verification/code")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                });
    }

    @Test
    @DisplayName(
            "The code sent at register counts: past the hourly limit a request is 429 RATE_LIMITED with Retry-After")
    void perUserHourly() throws Exception {
        // given register used 1 of 2
        Tokens caller = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        // when / then
        mvc.perform(requestCode(caller, "203.0.113.10")).andExpect(status().isAccepted());
        mvc.perform(requestCode(caller, "203.0.113.10"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Requests are limited per client IP across Users")
    void perIp() throws Exception {
        // given
        String address = "203.0.113.20";
        Tokens first = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        Tokens second = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        Tokens third = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        // when / then
        mvc.perform(requestCode(first, address)).andExpect(status().isAccepted());
        mvc.perform(requestCode(second, address)).andExpect(status().isAccepted());
        mvc.perform(requestCode(third, address))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }
}
