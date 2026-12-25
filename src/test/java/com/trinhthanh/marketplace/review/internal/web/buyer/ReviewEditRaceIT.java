package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editBody;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewed;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.ReviewSupport.Reviewed;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Two edits of one review at once (reviews ticket 06, NFR 7; contended write: the review's version). */
@IntegrationTest
@AutoConfigureMockMvc
class ReviewEditRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ReviewEditRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("NFR 7: two edits of one review apply one per version: one 200, one 409, and the totals match")
    void twoEditsApplyOnePerVersion() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Reviewed r =
                reviewed(mvc, jdbc, CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1), 5, "x", 0);
        String id = JsonPath.read(r.json(), "$.id");

        List<Integer> statuses = RaceSupport.raceAll(List.of(
                () -> mvc.perform(editReview(r.buyer(), id, editBody(1, "a")))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(editReview(r.buyer(), id, editBody(2, "b")))
                        .andReturn()
                        .getResponse()
                        .getStatus()));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(jdbc.queryForObject("select version from reviews", Long.class))
                .isEqualTo(1L);
        Boolean matches = jdbc.queryForObject("""
                select p.rating_sum = (select sum(rating) from reviews)
                   and p.stars_5 = 0 and p.rating_count = 1 and p.version = 1 from product_rating_stats p""", Boolean.class);
        assertThat(matches).isTrue();
    }
}
