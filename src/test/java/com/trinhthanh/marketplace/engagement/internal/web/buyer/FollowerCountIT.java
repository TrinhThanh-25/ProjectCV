package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.FollowSupport.followOk;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.shopId;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.unfollow;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import java.time.Duration;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** The Follower count on the public Shop page (ticket 04, stories 19-20). It is eventually consistent: tests wait. */
@IntegrationTest
@AutoConfigureMockMvc
class FollowerCountIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    FollowerCountIT(MockMvc mvc, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private String slug(Tokens seller) throws Exception {
        return JsonPath.read(
                mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.slug");
    }

    private String page(String slug) throws Exception {
        return mvc.perform(get("/api/v1/shops/" + slug))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    /** Waits until the page shows this count, then returns the page. */
    private void awaitCount(String slug, int expected) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(JsonPath.<Integer>read(page(slug), "$.followerCount"))
                        .isEqualTo(expected));
    }

    @Test
    @DisplayName("Story 19: two Buyers follow a Shop and the page shows 2; one unfollows and it shows 1")
    void countsFollowsAndUnfollows() throws Exception {
        Tokens seller = CartSupport.listed(mvc, db, images).seller();
        UUID shop = shopId(mvc, seller);
        String slug = slug(seller);
        Tokens one = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        Tokens two = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        followOk(mvc, one, shop);
        followOk(mvc, two, shop);
        awaitCount(slug, 2);

        mvc.perform(unfollow(one, shop));
        awaitCount(slug, 1);

        // NFR 10: the count is one more subselect of the page's single query, whatever the number of Followers.
        int withOne = QueryCounter.count(() -> page(slug));
        followOk(mvc, one, shop);
        awaitCount(slug, 2);
        assertThat(QueryCounter.count(() -> page(slug))).isEqualTo(withOne);
    }

    @Test
    @DisplayName("Story 20: a Shop nobody follows shows followerCount 0")
    void newShopShowsZero() throws Exception {
        String slug = slug(CartSupport.listed(mvc, db, images).seller());

        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> page(slug).contains("\"slug\""));

        assertThat(JsonPath.<Integer>read(page(slug), "$.followerCount")).isZero();
    }
}
