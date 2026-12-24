package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.listOrders;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.orderCounts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.trinhthanh.marketplace.testsupport.OrderFixtures;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The Buyer's Order list and counts (order-lifecycle ticket 03, stories 11–13; NFR 5, 11). */
@IntegrationTest
@AutoConfigureMockMvc
class BuyerOrderListIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    BuyerOrderListIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    /** Checks out one Variant of this Product and returns the Order's ID; the next checkout is a minute later. */
    private UUID place(Tokens buyer, Listed listed, UUID address) throws Exception {
        addOk(mvc, buyer, listed.variant(), 1);
        UUID order = OrderSupport.placeOne(mvc, buyer, address);
        clock.advance(Duration.ofMinutes(1));
        return order;
    }

    private String listJson(Tokens buyer, String query) throws Exception {
        return mvc.perform(listOrders(buyer, query))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static List<String> ids(String page) {
        return JsonPath.read(page, "$.content[*].id");
    }

    @Test
    @DisplayName("Story 11: Orders newest first, each with its Shop, status, placed time, payable and items")
    void listsNewestFirstWithFields() throws Exception {
        // given
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID older = place(buyer, first, address);
        UUID newer = place(buyer, second, address);
        String shop = mvc.perform(get("/api/v1/seller/shop")
                        .header(HttpHeaders.AUTHORIZATION, second.seller().bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String product = mvc.perform(get("/api/v1/seller/products/" + second.product())
                        .header(HttpHeaders.AUTHORIZATION, second.seller().bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // when
        String page = listJson(buyer, "");

        // then
        assertThat(ids(page)).containsExactly(newer.toString(), older.toString());
        Map<String, Object> top = JsonPath.read(page, "$.content[0]");
        assertThat(top).containsOnlyKeys("id", "shop", "status", "placedAt", "payableTotal", "items");
        assertThat(JsonPath.<Map<String, Object>>read(page, "$.content[0].shop"))
                .containsOnlyKeys("id", "name", "slug")
                .containsEntry("id", JsonPath.read(shop, "$.id"))
                .containsEntry("name", JsonPath.read(shop, "$.name"))
                .containsEntry("slug", JsonPath.read(shop, "$.slug"));
        assertThat(JsonPath.<String>read(page, "$.content[0].status")).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(JsonPath.<String>read(page, "$.content[0].placedAt")).isNotBlank();
        assertThat(JsonPath.<String>read(page, "$.content[0].payableTotal.amount"))
                .isEqualTo("130000");
        assertThat(JsonPath.<Map<String, Object>>read(page, "$.content[0].items[0]"))
                .containsOnlyKeys("productName", "optionValues", "image", "quantity")
                .containsEntry("productName", JsonPath.read(product, "$.name"))
                .containsEntry("quantity", 1);
        assertThat(JsonPath.<String>read(page, "$.content[0].items[0].image.id"))
                .isNotBlank();
        assertThat(JsonPath.<Object>read(page, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("Story 11: a cursor pages through the Orders, newest first, ending with a null cursor")
    void pagesWithCursor() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID a = place(buyer, listed, address);
        UUID b = place(buyer, listed, address);
        UUID c = place(buyer, listed, address);

        // when
        String page1 = listJson(buyer, "size=2");
        String cursor = JsonPath.read(page1, "$.nextCursor");
        String page2 = listJson(buyer, "size=2&cursor=" + cursor);

        // then
        assertThat(ids(page1)).containsExactly(c.toString(), b.toString());
        assertThat(cursor).isNotBlank();
        assertThat(ids(page2)).containsExactly(a.toString());
        assertThat(JsonPath.<Object>read(page2, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("Story 12: a status filter returns only the Orders in that status")
    void filtersByStatus() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID awaiting = place(buyer, listed, address);
        UUID unpaid = place(buyer, listed, address);
        OrderFixtures.awaitingPayment(jdbc, unpaid);

        // when
        List<String> confirming = ids(listJson(buyer, "status=AWAITING_CONFIRMATION"));
        List<String> paying = ids(listJson(buyer, "status=AWAITING_PAYMENT"));
        List<String> shipped = ids(listJson(buyer, "status=SHIPPED"));

        // then
        assertThat(confirming).containsExactly(awaiting.toString());
        assertThat(paying).containsExactly(unpaid.toString());
        assertThat(shipped).isEmpty();
    }

    @Test
    @DisplayName("Story 12: an EXPIRED Order is absent without a filter and present under ?status=EXPIRED")
    void expiredOnlyUnderItsFilter() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID kept = place(buyer, listed, address);
        UUID expired = place(buyer, listed, address);
        OrderFixtures.expired(jdbc, expired);

        // when
        List<String> unfiltered = ids(listJson(buyer, ""));
        List<String> filtered = ids(listJson(buyer, "status=EXPIRED"));

        // then
        assertThat(unfiltered).containsExactly(kept.toString());
        assertThat(filtered).containsExactly(expired.toString());
    }

    @Test
    @DisplayName("Story 12: an unknown status is 400 VALIDATION_FAILED")
    void unknownStatusIs400() throws Exception {
        // given
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // when / then: MockMvc asserts on the answer it performs
        mvc.perform(listOrders(buyer, "status=LOST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("Story 13: a count for every status but EXPIRED, zero included; other Buyers' Orders don't count")
    void countsEveryStatusButExpired() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        place(buyer, listed, address);
        place(buyer, listed, address);
        OrderFixtures.awaitingPayment(jdbc, place(buyer, listed, address));
        OrderFixtures.expired(jdbc, place(buyer, listed, address));
        Tokens other = OrderSupport.verifiedBuyer(mvc, db);
        place(other, listed, OrderSupport.address(mvc, other));

        // when
        String body = mvc.perform(orderCounts(buyer))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(JsonPath.<List<String>>read(body, "$[*].status"))
                .containsExactly(
                        "AWAITING_PAYMENT", "AWAITING_CONFIRMATION", "CONFIRMED", "SHIPPED", "COMPLETED", "CANCELLED");
        assertThat(JsonPath.<List<Integer>>read(body, "$[*].count")).containsExactly(1, 2, 0, 0, 0, 0);
    }

    @Test
    @DisplayName("NFR 11: the counts take the same number of queries with no Orders as with Orders in every status")
    void countsQueryCountIsFixed() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens none = OrderSupport.verifiedBuyer(mvc, db);
        Tokens some = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, some);
        place(some, listed, address);
        OrderFixtures.awaitingPayment(jdbc, place(some, listed, address));
        OrderFixtures.expired(jdbc, place(some, listed, address));

        // when
        int forNone = QueryCounter.count(() -> mvc.perform(orderCounts(none)).andExpect(status().isOk()));
        int forSome = QueryCounter.count(() -> mvc.perform(orderCounts(some)).andExpect(status().isOk()));

        // then
        assertThat(forSome).isEqualTo(forNone);
    }

    @Test
    @DisplayName("NFR 5: size above 100 is 400 VALIDATION_FAILED")
    void sizeAbove100Is400() throws Exception {
        // given
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // when / then: MockMvc asserts on the answer it performs
        mvc.perform(listOrders(buyer, "size=101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("NFR 5: a cursor that does not decode is 400 VALIDATION_FAILED")
    void tamperedCursorIs400() throws Exception {
        // given
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // when / then: MockMvc asserts on the answer it performs
        for (String cursor : List.of("garbage", "bm90LWEtY3Vyc29y", "MjAyNi0xMi0yM1QxMDowMDowMFp8bm90LWEtdXVpZA")) {
            mvc.perform(listOrders(buyer, "cursor=" + cursor))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    @DisplayName("NFR 11: the number of queries does not grow with the page")
    void queryCountIsFixed() throws Exception {
        // given: one Order against four, of three Shops, one with two items
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed twoVariants = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        Tokens one = OrderSupport.verifiedBuyer(mvc, db);
        place(one, first, OrderSupport.address(mvc, one));
        Tokens many = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, many);
        place(many, first, address);
        place(many, second, address);
        addOk(mvc, many, twoVariants.variants().get(0), 1);
        addOk(mvc, many, twoVariants.variants().get(1), 2);
        OrderSupport.placeOne(mvc, many, address);
        place(many, second, address);
        assertThat(ids(listJson(many, ""))).hasSize(4);

        // when
        int forOne = QueryCounter.count(() -> mvc.perform(listOrders(one, "")).andExpect(status().isOk()));
        int forMany = QueryCounter.count(() -> mvc.perform(listOrders(many, "")).andExpect(status().isOk()));

        // then
        assertThat(forMany).isEqualTo(forOne);
    }
}
