package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** A Product's rating statistics, read publicly (reviews ticket 04, story 19). */
@IntegrationTest
@AutoConfigureMockMvc
class ReviewStatisticsIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ReviewStatisticsIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private String statistics(UUID product) throws Exception {
        return mvc.perform(get("/api/v1/products/" + product + "/review-statistics"))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("Story 19: ratings 5, 4 and 4 give average 4.3, count 3 and the star breakdown")
    void averageCountAndBreakdown() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
        reviewed(mvc, jdbc, listed, 5, "a", 0);
        reviewed(mvc, jdbc, listed, 4, "b", 0);
        reviewed(mvc, jdbc, listed, 4, "c", 0);

        String json = statistics(listed.product());

        assertThat(JsonPath.<Double>read(json, "$.average")).isEqualTo(4.3);
        assertThat(JsonPath.<Integer>read(json, "$.count")).isEqualTo(3);
        assertThat(JsonPath.<Integer>read(json, "$.breakdown.5")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(json, "$.breakdown.4")).isEqualTo(2);
        assertThat(JsonPath.<Integer>read(json, "$.breakdown.3")).isZero();
        assertThat(JsonPath.<Integer>read(json, "$.breakdown.2")).isZero();
        assertThat(JsonPath.<Integer>read(json, "$.breakdown.1")).isZero();
    }

    @Test
    @DisplayName("Story 19: a Product with no reviews, and an unknown one, have a null average and zeros")
    void noReviewsGivesNullAverage() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);

        for (UUID product : new UUID[] {listed.product(), UUID.randomUUID()}) {
            String json = statistics(product);
            assertThat(JsonPath.<Object>read(json, "$.average")).isNull();
            assertThat(JsonPath.<Integer>read(json, "$.count")).isZero();
            for (int star = 1; star <= 5; star++) {
                assertThat(JsonPath.<Integer>read(json, "$.breakdown." + star)).isZero();
            }
        }
    }
}
