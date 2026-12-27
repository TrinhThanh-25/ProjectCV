package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.createReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editBody;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewBody;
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
import org.springframework.test.web.servlet.MockMvc;

/**
 * The per-User review-create limit (reviews ticket 07, story 31, NFR 4), at its production value. It is taken before
 * the Idempotency-Key, so creates refused for an unknown Order item use up the allowance too.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ReviewCreateRateLimitIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    ReviewCreateRateLimitIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private void createTwentyTimes(Tokens buyer) throws Exception {
        for (int i = 0; i < 20; i++) {
            mvc.perform(createReview(buyer, reviewBody(UUID.randomUUID(), 5))).andExpect(status().isNotFound());
        }
    }

    @Test
    @DisplayName(
            "Story 31: the 21st create in an hour is 429 RATE_LIMITED with Retry-After; another User is not limited")
    void twentyFirstCreateInAnHourIs429() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        createTwentyTimes(buyer);

        mvc.perform(createReview(buyer, reviewBody(UUID.randomUUID(), 5)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        Tokens other = OrderSupport.verifiedBuyer(mvc, db);
        mvc.perform(createReview(other, reviewBody(UUID.randomUUID(), 5))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Story 31: edits are not counted, and are still allowed once creating is limited")
    void editsAreNotCounted() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        for (int i = 0; i < 25; i++) {
            mvc.perform(editReview(buyer, UUID.randomUUID().toString(), editBody(4, "x")))
                    .andExpect(status().isNotFound());
        }

        createTwentyTimes(buyer);

        mvc.perform(editReview(buyer, UUID.randomUUID().toString(), editBody(4, "x")))
                .andExpect(status().isNotFound());
        mvc.perform(createReview(buyer, reviewBody(UUID.randomUUID(), 5))).andExpect(status().isTooManyRequests());
    }
}
