package com.trinhthanh.marketplace.promotion.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.claim;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** The Claim limit at its production value (vouchers ticket 04, story 21, NFR 4). */
@IntegrationTest
@AutoConfigureMockMvc
// Same properties as the other production-value limit IT, so both share one cached context (connection limit).
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.checkout-user.requests=10",
            "marketplace.rate-limit.limits.voucher-claim-user.requests=10"
        })
class VoucherClaimRateLimitIT {

    private final MockMvc mvc;

    VoucherClaimRateLimitIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    @DisplayName("Story 21: 10 failed Claims pass, the 11th is 429 RATE_LIMITED with Retry-After; another User is not")
    void eleventhAttemptIs429() throws Exception {
        Tokens buyer = AuthSupport.registerMobile(mvc);
        for (int i = 0; i < 10; i++) {
            mvc.perform(claim(buyer, "NOSUCHCODE" + i)).andExpect(status().isNotFound());
        }

        mvc.perform(claim(buyer, "NOSUCHCODE"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        mvc.perform(claim(AuthSupport.registerMobile(mvc), "NOSUCHCODE")).andExpect(status().isNotFound());
    }
}
