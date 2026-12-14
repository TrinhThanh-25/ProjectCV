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

/** The per-minute limit on sending Verification codes (email-verification-and-reset, ticket 03). */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "marketplace.rate-limit.limits.verification-send-user-minute.requests=1")
class VerificationSendMinuteLimitIT {

    private final MockMvc mvc;

    VerificationSendMinuteLimitIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    @DisplayName("A code request right after register is 429 RATE_LIMITED with Retry-After")
    void rightAfterRegister() throws Exception {
        // given the code sent at register used the 1 per minute
        Tokens caller = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        // when / then
        mvc.perform(post("/api/v1/me/email-verification/code").header(HttpHeaders.AUTHORIZATION, caller.bearer()))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }
}
