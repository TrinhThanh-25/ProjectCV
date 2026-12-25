package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.createReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewBody;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.ReviewSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Two creates for one Order item (reviews ticket 02, NFR 7; contended write: the unique Order item). */
@IntegrationTest
@AutoConfigureMockMvc
class ReviewCreateRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ReviewCreateRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("NFR 7: two creates for one Order item make one review, one 201 and one 409, and count once")
    void twoCreatesForOneItemMakeOne() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Placed placed = ReviewSupport.received(
                mvc, buyer, CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1));
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() ->
                        JsonPath.<Integer>read(ReviewSupport.pendingJson(mvc, buyer, ""), "$.content.length()") == 1);
        UUID item = jdbc.queryForObject("select id from order_items where order_id = ?", UUID.class, placed.order());

        List<Integer> statuses = RaceSupport.raceAll(
                2,
                () -> mvc.perform(createReview(buyer, reviewBody(item, 5)))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from reviews", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select rating_count from product_rating_stats", Long.class))
                .isEqualTo(1L);
    }
}
