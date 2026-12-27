package com.trinhthanh.marketplace.identity.internal.web.buyer;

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

    /** Registers from its own address, so the code sent at register counts against that address only. */
    private Tokens registerFrom(String address) throws Exception {
        return AuthSupport.tokensOf(
                mvc.perform(fromAddress(
                                AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true),
                                address))
                        .andReturn()
                        .getResponse(),
                true);
    }

    private static MockHttpServletRequestBuilder fromAddress(MockHttpServletRequestBuilder request, String address) {
        return request.with(sent -> {
            sent.setRemoteAddr(address);
            return sent;
        });
    }

    private static MockHttpServletRequestBuilder requestCode(Tokens caller, String address) {
        return fromAddress(
                post("/api/v1/me/email-verification/code").header(HttpHeaders.AUTHORIZATION, caller.bearer()), address);
    }

    @Test
    @DisplayName(
            "The code sent at register counts: past the hourly limit a request is 429 RATE_LIMITED with Retry-After")
    void perUserHourly() throws Exception {
        // given register used 1 of 2
        Tokens caller = registerFrom("203.0.113.9");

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
        Tokens first = registerFrom("203.0.113.21");
        Tokens second = registerFrom("203.0.113.22");
        Tokens third = registerFrom("203.0.113.23");

        // when / then
        mvc.perform(requestCode(first, address)).andExpect(status().isAccepted());
        mvc.perform(requestCode(second, address)).andExpect(status().isAccepted());
        mvc.perform(requestCode(third, address))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("The code sent at register counts toward the per-IP limit too")
    void registerCountsPerIp() throws Exception {
        // given register used 1 of the 2 sends for the address
        String address = "203.0.113.30";
        registerFrom(address);
        Tokens other = registerFrom("203.0.113.31");

        // when / then
        mvc.perform(requestCode(other, address)).andExpect(status().isAccepted());
        mvc.perform(fromAddress(
                        AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true), address))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }
}
