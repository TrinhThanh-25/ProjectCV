package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.createReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editBody;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewBody;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.ReviewSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Many Buyers review one Product at once (reviews ticket 03, NFR 7; contended write: the statistics row). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductStatisticsRaceIT {

    private static final int BUYERS = 6;

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ProductStatisticsRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("NFR 7: parallel creates on one Product leave its sum, count and stars equal to a recount")
    void parallelCreatesMatchRecount() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
        CartSupport.setOnHand(mvc, listed, 0, 100);
        List<Callable<Integer>> creates = new ArrayList<>();
        for (int i = 0; i < BUYERS; i++) {
            String email = AuthSupport.newEmail();
            Tokens buyer = AuthSupport.register(mvc, email, true);
            db.markEmailVerified(email);
            Placed placed = ReviewSupport.received(mvc, buyer, listed);
            UUID item =
                    jdbc.queryForObject("select id from order_items where order_id = ?", UUID.class, placed.order());
            int rating = i % 5 + 1;
            Awaitility.await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> JsonPath.<Integer>read(ReviewSupport.pendingJson(mvc, buyer, ""), "$.content.length()")
                            == 1);
            creates.add(() -> mvc.perform(createReview(buyer, reviewBody(item, rating)))
                    .andReturn()
                    .getResponse()
                    .getStatus());
        }

        List<Integer> statuses = RaceSupport.raceAll(creates);

        assertThat(statuses).containsOnly(201);
        Boolean matches = jdbc.queryForObject("""
                select p.rating_count = (select count(*) from reviews)
                   and p.rating_sum = (select sum(rating) from reviews)
                   and p.stars_1 = (select count(*) from reviews where rating = 1)
                   and p.stars_2 = (select count(*) from reviews where rating = 2)
                   and p.stars_3 = (select count(*) from reviews where rating = 3)
                   and p.stars_4 = (select count(*) from reviews where rating = 4)
                   and p.stars_5 = (select count(*) from reviews where rating = 5)
                   and p.version = ? from product_rating_stats p""", Boolean.class, BUYERS - 1L);
        assertThat(matches).isTrue();
        assertThat(IdentityDb.count(jdbc, "select rating_count from product_rating_stats"))
                .isEqualTo(BUYERS);
    }

    @Test
    @DisplayName("NFR 7: parallel creates and edits on one Product leave its totals equal to a recount")
    void parallelCreatesAndEditsMatchRecount() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
        CartSupport.setOnHand(mvc, listed, 0, 100);
        List<Callable<Integer>> writes = new ArrayList<>();
        for (int i = 0; i < BUYERS; i++) {
            ReviewSupport.Reviewed reviewed = ReviewSupport.reviewed(mvc, jdbc, listed, 5, "first", 0);
            String id = JsonPath.read(reviewed.json(), "$.id");
            int rating = i % 4 + 1;
            writes.add(() -> mvc.perform(editReview(reviewed.buyer(), id, editBody(rating, "edited")))
                    .andReturn()
                    .getResponse()
                    .getStatus());
        }
        for (int i = 0; i < BUYERS; i++) {
            String email = AuthSupport.newEmail();
            Tokens buyer = AuthSupport.register(mvc, email, true);
            db.markEmailVerified(email);
            Placed placed = ReviewSupport.received(mvc, buyer, listed);
            UUID item =
                    jdbc.queryForObject("select id from order_items where order_id = ?", UUID.class, placed.order());
            Awaitility.await()
                    .atMost(Duration.ofSeconds(5))
                    .until(() -> JsonPath.<Integer>read(ReviewSupport.pendingJson(mvc, buyer, ""), "$.content.length()")
                            == 1);
            int rating = i % 5 + 1;
            writes.add(() -> mvc.perform(createReview(buyer, reviewBody(item, rating)))
                    .andReturn()
                    .getResponse()
                    .getStatus());
        }

        List<Integer> statuses = RaceSupport.raceAll(writes);

        assertThat(statuses).doesNotContain(409, 500);
        Boolean matches = jdbc.queryForObject("""
                select p.rating_count = (select count(*) from reviews)
                   and p.rating_sum = (select sum(rating) from reviews)
                   and p.stars_1 = (select count(*) from reviews where rating = 1)
                   and p.stars_2 = (select count(*) from reviews where rating = 2)
                   and p.stars_3 = (select count(*) from reviews where rating = 3)
                   and p.stars_4 = (select count(*) from reviews where rating = 4)
                   and p.stars_5 = (select count(*) from reviews where rating = 5)
                   from product_rating_stats p""", Boolean.class);
        assertThat(matches).isTrue();
        assertThat(IdentityDb.count(jdbc, "select rating_count from product_rating_stats"))
                .isEqualTo(BUYERS * 2);
    }
}
