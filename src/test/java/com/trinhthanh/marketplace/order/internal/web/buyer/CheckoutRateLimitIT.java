package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.checkout;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The per-User checkout limit (ticket 02, NFR 4), at its production value. The limit is taken before anything else, so
 * checkouts refused for an empty Cart use up the allowance too.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.checkout-user.requests=10",
            "marketplace.rate-limit.limits.voucher-claim-user.requests=10"
        })
class CheckoutRateLimitIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    CheckoutRateLimitIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName(
            "NFR 4: the 11th checkout in a minute is 429 RATE_LIMITED with Retry-After; another User is not limited")
    void eleventhCheckoutInAMinuteIs429() throws Exception {
        // given 10 checkouts already sent
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        for (int i = 0; i < 10; i++) {
            mvc.perform(checkout(buyer, address)).andExpect(status().isUnprocessableContent());
        }

        // when / then
        mvc.perform(checkout(buyer, address))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        Tokens other = OrderSupport.verifiedBuyer(mvc, db);
        mvc.perform(checkout(other, OrderSupport.address(mvc, other))).andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Buy-now story 6, NFR 3: buy-now requests use up the same allowance as cart checkouts")
    void buyNowCountsTowardTheSameLimit() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        for (int i = 0; i < 10; i++) {
            mvc.perform(OrderSupport.buyNow(buyer, address, UUID.randomUUID(), 1))
                    .andExpect(status().isUnprocessableContent());
        }

        mvc.perform(checkout(buyer, address)).andExpect(status().isTooManyRequests());
        mvc.perform(OrderSupport.buyNow(buyer, address, UUID.randomUUID(), 1))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }
}
