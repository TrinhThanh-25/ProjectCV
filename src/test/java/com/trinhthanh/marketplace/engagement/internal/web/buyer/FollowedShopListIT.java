package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.FollowSupport.followOk;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.list;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.listJson;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.reactivateShop;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.shopId;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.unfollow;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Listing the followed Shops (ticket 03, stories 15, 16, 17; NFR 4, 6, 10). */
@IntegrationTest
@AutoConfigureMockMvc
class FollowedShopListIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    FollowedShopListIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    /** Follows each Shop one minute after the one before. */
    private void followInOrder(Tokens buyer, List<UUID> shops) throws Exception {
        for (UUID shop : shops) {
            followOk(mvc, buyer, shop);
            clock.advance(Duration.ofMinutes(1));
        }
    }

    private List<String> ids(String body) {
        return JsonPath.read(body, "$.content[*].shopId");
    }

    @Test
    @DisplayName("Story 15 and NFR 4: newest followed first, with exactly the fields a Buyer needs")
    void listsNewestFollowedFirstWithFields() throws Exception {
        Tokens first = seller();
        Tokens second = seller();
        UUID logo = images.confirmedJpeg(second);
        mvc.perform(put("/api/v1/seller/shop")
                        .header(HttpHeaders.AUTHORIZATION, second.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Logo Shop %s","addressLine":"%s","logoImageId":"%s"}""".formatted(UUID.randomUUID(), SellerSupport.ADDRESS, logo)))
                .andExpect(status().isOk());
        UUID firstShop = shopId(mvc, first);
        UUID secondShop = shopId(mvc, second);
        Tokens buyer = buyer();
        followInOrder(buyer, List.of(firstShop, secondShop));

        String body = listJson(mvc, buyer, "");
        assertThat(ids(body)).containsExactly(secondShop.toString(), firstShop.toString());
        mvc.perform(list(buyer, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextCursor").value((Object) null))
                .andExpect(jsonPath("$.content[0].slug").isNotEmpty())
                .andExpect(jsonPath("$.content[0].name").value(org.hamcrest.Matchers.startsWith("Logo Shop")))
                .andExpect(jsonPath("$.content[0].logo.urls.md").isNotEmpty())
                .andExpect(jsonPath("$.content[0].followedAt").isNotEmpty())
                .andExpect(jsonPath("$.content[1].logo").value((Object) null));
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.content[0]").keySet())
                .containsExactlyInAnyOrder("shopId", "slug", "name", "logo", "followedAt");
    }

    @Test
    @DisplayName("Story 15: unfollowing and following the oldest again puts it first, with a new followedAt")
    void refollowMovesFirst() throws Exception {
        List<UUID> shops = List.of(shopId(mvc, seller()), shopId(mvc, seller()), shopId(mvc, seller()));
        Tokens buyer = buyer();
        followInOrder(buyer, shops);
        String before = listJson(mvc, buyer, "");
        mvc.perform(unfollow(buyer, shops.get(0)));
        followOk(mvc, buyer, shops.get(0));
        String after = listJson(mvc, buyer, "");
        assertThat(ids(after))
                .containsExactly(
                        shops.get(0).toString(),
                        shops.get(2).toString(),
                        shops.get(1).toString());
        assertThat(JsonPath.<String>read(after, "$.content[0].followedAt"))
                .isNotEqualTo(JsonPath.<String>read(before, "$.content[2].followedAt"));
    }

    @Test
    @DisplayName("Story 15: a cursor pages through the list, newest first, ending with a null cursor")
    void pagesWithCursor() throws Exception {
        List<UUID> shops = List.of(shopId(mvc, seller()), shopId(mvc, seller()), shopId(mvc, seller()));
        Tokens buyer = buyer();
        followInOrder(buyer, shops);
        String page1 = listJson(mvc, buyer, "size=2");
        assertThat(ids(page1))
                .containsExactly(shops.get(2).toString(), shops.get(1).toString());
        String cursor = JsonPath.read(page1, "$.nextCursor");
        assertThat(cursor).isNotBlank();
        String page2 = listJson(mvc, buyer, "size=2&cursor=" + cursor);
        assertThat(ids(page2)).containsExactly(shops.get(0).toString());
        assertThat(JsonPath.<Object>read(page2, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("Story 15: Follows made in the same instant keep one order across pages")
    void sameInstantPagesWithoutRepeats() throws Exception {
        Tokens buyer = buyer();
        for (int i = 0; i < 3; i++) {
            followOk(mvc, buyer, shopId(mvc, seller()));
        }
        String page1 = listJson(mvc, buyer, "size=2");
        String page2 = listJson(mvc, buyer, "size=2&cursor=" + JsonPath.read(page1, "$.nextCursor"));
        List<String> all = new ArrayList<>(ids(page1));
        all.addAll(ids(page2));
        assertThat(all).hasSize(3).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Story 16: a deactivated Shop drops out of the list and comes back with its old followedAt")
    void inactiveShopDropsOutAndComesBack() throws Exception {
        Tokens seller = seller();
        UUID shop = shopId(mvc, seller);
        Tokens buyer = buyer();
        followOk(mvc, buyer, shop);
        String followedAt = JsonPath.read(listJson(mvc, buyer, ""), "$.content[0].followedAt");
        clock.advance(Duration.ofMinutes(1));
        CartSupport.deactivateShop(mvc, seller);
        assertThat(ids(listJson(mvc, buyer, ""))).isEmpty();
        reactivateShop(mvc, seller);
        String back = listJson(mvc, buyer, "");
        assertThat(ids(back)).containsExactly(shop.toString());
        assertThat(JsonPath.<String>read(back, "$.content[0].followedAt")).isEqualTo(followedAt);
    }

    @Test
    @DisplayName("Story 17: a new Buyer's list is empty")
    void emptyForNewUser() throws Exception {
        mvc.perform(list(buyer(), ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.nextCursor").value((Object) null));
    }

    @Test
    @DisplayName("NFR 6: a size above 100 is 400 VALIDATION_FAILED")
    void sizeAbove100Is400() throws Exception {
        mvc.perform(list(buyer(), "size=101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("NFR 6: a cursor that does not decode is 400 VALIDATION_FAILED")
    void tamperedCursorIs400() throws Exception {
        Tokens buyer = buyer();
        for (String cursor : List.of("garbage", "bm90LWEtY3Vyc29y", "MjAyNi0xMi0yM1QxMDowMDowMFp8bm90LWEtdXVpZA")) {
            mvc.perform(list(buyer, "cursor=" + cursor))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    @DisplayName("NFR 10: the number of queries does not grow with the page")
    void queryCountIsFixed() throws Exception {
        Tokens one = buyer();
        Tokens many = buyer();
        followOk(mvc, one, shopId(mvc, seller()));
        for (int i = 0; i < 5; i++) {
            followOk(mvc, many, shopId(mvc, seller()));
        }
        assertThat(JsonPath.<Integer>read(listJson(mvc, many, ""), "$.content.length()"))
                .isEqualTo(5);

        int forOne = QueryCounter.count(() -> mvc.perform(list(one, "")).andExpect(status().isOk()));
        int forMany = QueryCounter.count(() -> mvc.perform(list(many, "")).andExpect(status().isOk()));
        assertThat(forMany).isEqualTo(forOne);
    }
}
