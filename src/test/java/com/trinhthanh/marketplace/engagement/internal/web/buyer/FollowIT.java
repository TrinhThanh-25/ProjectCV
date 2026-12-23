package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.FollowSupport.check;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.follow;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.followOk;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.listJson;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.shopId;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.unfollow;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Following and unfollowing a Shop (ticket 03, stories 11, 12, 13, 14; NFR 2, 11). */
@IntegrationTest
@AutoConfigureMockMvc
class FollowIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    FollowIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    private UUID shop() throws Exception {
        return shopId(mvc, CartSupport.listed(mvc, db, images).seller());
    }

    @Test
    @DisplayName("Story 11: a Buyer follows an active Shop and finds it in their list")
    void followsShop() throws Exception {
        UUID shop = shop();
        Tokens buyer = buyer();
        mvc.perform(follow(buyer, shop)).andExpect(status().isNoContent());
        assertThat(JsonPath.<List<String>>read(listJson(mvc, buyer, ""), "$.content[*].shopId"))
                .containsExactly(shop.toString());
        assertThat(jdbc.queryForObject(
                        "select status || ':' || version from shop_follows where shop_id = ?", String.class, shop))
                .isEqualTo("FOLLOWING:0");
    }

    @Test
    @DisplayName("Story 12: following again answers 204 and changes nothing, so followedAt stays")
    void followingAgainChangesNothing() throws Exception {
        UUID shop = shop();
        Tokens buyer = buyer();
        followOk(mvc, buyer, shop);
        String before = listJson(mvc, buyer, "");
        clock.advance(Duration.ofMinutes(5));
        mvc.perform(follow(buyer, shop)).andExpect(status().isNoContent());
        assertThat(listJson(mvc, buyer, "")).isEqualTo(before);
        assertThat(jdbc.queryForObject(
                        "select count(*) || ':' || max(version) from shop_follows where shop_id = ?",
                        String.class,
                        shop))
                .isEqualTo("1:0");
    }

    @Test
    @DisplayName("Story 13 and NFR 2: an inactive Shop and an unknown ID answer the same 404")
    void inactiveAndUnknownShopAnswerTheSame404() throws Exception {
        Tokens buyer = buyer();
        Listed inactive = CartSupport.listed(mvc, db, images);
        UUID inactiveShop = shopId(mvc, inactive.seller());
        CartSupport.deactivateShop(mvc, inactive.seller());

        String unknown = mvc.perform(follow(buyer, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENGAGEMENT_SHOP_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String body = mvc.perform(follow(buyer, inactiveShop))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(withoutInstance(body)).isEqualTo(withoutInstance(unknown));
        assertThat(JsonPath.<Integer>read(listJson(mvc, buyer, ""), "$.content.length()"))
                .isZero();
    }

    /** The body with the request path blanked, since each request names its own Shop. */
    private static String withoutInstance(String problem) {
        return problem.replaceAll("\"instance\":\"[^\"]*\"", "");
    }

    @Test
    @DisplayName("Story 14 and NFR 11: unfollowing keeps the row as UNFOLLOWED and following again flips it back")
    void unfollowKeepsRowAsUnfollowed() throws Exception {
        UUID shop = shop();
        Tokens buyer = buyer();
        followOk(mvc, buyer, shop);
        mvc.perform(unfollow(buyer, shop)).andExpect(status().isNoContent());
        assertThat(JsonPath.<Integer>read(listJson(mvc, buyer, ""), "$.content.length()"))
                .isZero();
        assertThat(jdbc.queryForObject(
                        "select status || ':' || version from shop_follows where shop_id = ?", String.class, shop))
                .isEqualTo("UNFOLLOWED:1");
        followOk(mvc, buyer, shop);
        assertThat(jdbc.queryForObject(
                        "select count(*) || ':' || max(status) || ':' || max(version) from shop_follows where shop_id = ?",
                        String.class,
                        shop))
                .isEqualTo("1:FOLLOWING:2");
    }

    @Test
    @DisplayName("Story 14: unfollowing a Shop that was never followed is 204 and writes nothing")
    void unfollowingAbsentIs204() throws Exception {
        UUID shop = shop();
        Tokens buyer = buyer();
        mvc.perform(unfollow(buyer, shop)).andExpect(status().isNoContent());
        followOk(mvc, buyer, shop);
        mvc.perform(unfollow(buyer, shop)).andExpect(status().isNoContent());
        mvc.perform(unfollow(buyer, shop)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(
                        "select status || ':' || version from shop_follows where shop_id = ?", String.class, shop))
                .isEqualTo("UNFOLLOWED:1");
        mvc.perform(unfollow(buyer, UUID.randomUUID())).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Story 21: a Seller following their own Shop is 422, writes nothing and leaves the Follower count")
    void ownShopIs422() throws Exception {
        Tokens seller = CartSupport.listed(mvc, db, images).seller();
        UUID shop = shopId(mvc, seller);
        String slug = JsonPath.read(
                mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.slug");

        mvc.perform(follow(seller, shop))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ENGAGEMENT_OWN_SHOP"));

        assertThat(jdbc.queryForObject("select count(*) from shop_follows where shop_id = ?", Integer.class, shop))
                .isZero();
        // A Buyer's follow is the next event; the count reaching 1 and no more shows the refused call published none.
        followOk(mvc, buyer(), shop);
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(JsonPath.<Integer>read(
                                mvc.perform(get("/api/v1/shops/" + slug))
                                        .andReturn()
                                        .getResponse()
                                        .getContentAsString(),
                                "$.followerCount"))
                        .isEqualTo(1));
    }

    @Test
    @DisplayName("Story 11: Buyers follow independently of each other")
    void buyersAreIndependent() throws Exception {
        UUID shop = shop();
        Tokens one = buyer();
        Tokens other = buyer();
        followOk(mvc, one, shop);
        mvc.perform(unfollow(other, shop)).andExpect(status().isNoContent());
        mvc.perform(check(one, shop)).andExpect(jsonPath("$.following").value(true));
    }

    @Test
    @DisplayName("A path that is not a UUID is 400, and a missing token is 401")
    void malformedIdIs400AndTokenIsRequired() throws Exception {
        mvc.perform(follow(buyer(), "not-a-uuid")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/me/followed-shops/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/followed-shops").header(HttpHeaders.AUTHORIZATION, "Bearer nope"))
                .andExpect(status().isUnauthorized());
    }
}
