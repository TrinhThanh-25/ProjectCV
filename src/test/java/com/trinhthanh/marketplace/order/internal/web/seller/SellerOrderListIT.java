package com.trinhthanh.marketplace.order.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerOrderCounts;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerOrders;
import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The Seller's Order list and counts (order-lifecycle ticket 04, stories 17, 18, 20; NFR 1, 5, 11). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerOrderListIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    SellerOrderListIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    /** Checks out one unit of this Product's Variant and returns the Order's ID; the next checkout is a minute later. */
    private UUID place(Tokens buyer, Listed listed, UUID address) throws Exception {
        addOk(mvc, buyer, listed.variant(), 1);
        UUID order = OrderSupport.placeOne(mvc, buyer, address);
        clock.advance(Duration.ofMinutes(1));
        return order;
    }

    private String listJson(Tokens seller, String query) throws Exception {
        return mvc.perform(sellerOrders(seller, query))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static List<String> ids(String page) {
        return JsonPath.read(page, "$.content[*].id");
    }

    @Test
    @DisplayName("Story 17: the Shop's own Orders newest first, in offset pages, and no one else's")
    void listsOwnShopNewestFirst() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Listed elsewhere = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID a = place(buyer, listed, address);
        place(buyer, elsewhere, address);
        UUID b = place(buyer, listed, address);
        UUID c = place(buyer, listed, address);

        // when
        String all = listJson(listed.seller(), "");
        String page0 = listJson(listed.seller(), "size=2");
        String page1 = listJson(listed.seller(), "size=2&page=1");

        // then
        assertThat(ids(all)).containsExactly(c.toString(), b.toString(), a.toString());
        assertThat(ids(page0)).containsExactly(c.toString(), b.toString());
        assertThat(ids(page1)).containsExactly(a.toString());
        assertThat(JsonPath.<Integer>read(page1, "$.page.totalElements")).isEqualTo(3);
        assertThat(JsonPath.<Integer>read(page1, "$.page.totalPages")).isEqualTo(2);
        assertThat(JsonPath.<String>read(all, "$.content[0].status")).isEqualTo("AWAITING_CONFIRMATION");
    }

    @Test
    @DisplayName("Story 17: a status filter returns only the Orders in that status")
    void filtersByStatus() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID awaiting = place(buyer, listed, address);
        UUID confirmed = place(buyer, listed, address);
        jdbc.update("update orders set status = 'CONFIRMED' where id = ?", confirmed);

        // when
        List<String> confirming = ids(listJson(listed.seller(), "status=AWAITING_CONFIRMATION"));
        List<String> done = ids(listJson(listed.seller(), "status=CONFIRMED"));
        List<String> shipped = ids(listJson(listed.seller(), "status=SHIPPED"));

        // then
        assertThat(confirming).containsExactly(awaiting.toString());
        assertThat(done).containsExactly(confirmed.toString());
        assertThat(shipped).isEmpty();
    }

    @Test
    @DisplayName("Story 20: AWAITING_PAYMENT and EXPIRED Orders never show, even when asked for by status")
    void unpaidOrdersNeverShow() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID kept = place(buyer, listed, address);
        OrderFixtures.awaitingPayment(jdbc, place(buyer, listed, address));
        OrderFixtures.expired(jdbc, place(buyer, listed, address));

        // when
        List<String> unfiltered = ids(listJson(listed.seller(), ""));
        String paying = listJson(listed.seller(), "status=AWAITING_PAYMENT");
        String expired = listJson(listed.seller(), "status=EXPIRED");

        // then
        assertThat(unfiltered).containsExactly(kept.toString());
        assertThat(ids(paying)).isEmpty();
        assertThat(ids(expired)).isEmpty();
        assertThat(JsonPath.<Integer>read(paying, "$.page.totalElements")).isZero();
    }

    @Test
    @DisplayName(
            "Story 18: a count for every status but AWAITING_PAYMENT and EXPIRED, zero included, of this Shop only")
    void countsLeaveOutUnpaidStatuses() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Listed elsewhere = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        place(buyer, listed, address);
        place(buyer, listed, address);
        jdbc.update("update orders set status = 'SHIPPED' where id = ?", place(buyer, listed, address));
        OrderFixtures.awaitingPayment(jdbc, place(buyer, listed, address));
        OrderFixtures.expired(jdbc, place(buyer, listed, address));
        place(buyer, elsewhere, address);

        // when
        String body = mvc.perform(sellerOrderCounts(listed.seller()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(JsonPath.<List<String>>read(body, "$[*].status"))
                .containsExactly("AWAITING_CONFIRMATION", "CONFIRMED", "SHIPPED", "COMPLETED", "CANCELLED");
        assertThat(JsonPath.<List<Integer>>read(body, "$[*].count")).containsExactly(2, 0, 1, 0, 0);
    }

    @Test
    @DisplayName("NFR 1: a Buyer without the SELLER role is 403 on all three reads")
    void buyerWithoutSellerRoleIs403() throws Exception {
        // given
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // when / then: MockMvc asserts on the answer it performs
        mvc.perform(sellerOrders(buyer, "")).andExpect(status().isForbidden());
        mvc.perform(sellerOrderCounts(buyer)).andExpect(status().isForbidden());
        mvc.perform(OrderSupport.sellerOrderDetail(buyer, UUID.randomUUID())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("NFR 1: a Seller without a Shop is 404 SHOP_NOT_FOUND on all three reads")
    void sellerWithoutShopIs404() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());

        // when / then: MockMvc asserts on the answer it performs
        mvc.perform(sellerOrders(seller, ""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        mvc.perform(sellerOrderCounts(seller))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        mvc.perform(OrderSupport.sellerOrderDetail(seller, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
    }

    @Test
    @DisplayName("NFR 5: size above 100 is 400 VALIDATION_FAILED, and so is an unknown status")
    void sizeAbove100Is400() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);

        // when / then: MockMvc asserts on the answer it performs
        mvc.perform(sellerOrders(listed.seller(), "size=101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(sellerOrders(listed.seller(), "status=LOST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("NFR 11: the number of queries does not grow with the page, and the counts take a fixed number")
    void queryCountIsFixed() throws Exception {
        // given: a Shop with one Order against a Shop with three Orders, one of two items
        Listed one = CartSupport.listed(mvc, db, images);
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed many = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        place(buyer, one, address);
        place(buyer, many, address);
        addOk(mvc, buyer, many.variants().get(0), 1);
        addOk(mvc, buyer, many.variants().get(1), 2);
        OrderSupport.placeOne(mvc, buyer, address);
        place(buyer, many, address);
        assertThat(ids(listJson(many.seller(), ""))).hasSize(3);

        // when
        int listOne = QueryCounter.count(
                () -> mvc.perform(sellerOrders(one.seller(), "")).andExpect(status().isOk()));
        int listMany = QueryCounter.count(
                () -> mvc.perform(sellerOrders(many.seller(), "")).andExpect(status().isOk()));
        int countsOne = QueryCounter.count(
                () -> mvc.perform(sellerOrderCounts(one.seller())).andExpect(status().isOk()));
        int countsMany = QueryCounter.count(
                () -> mvc.perform(sellerOrderCounts(many.seller())).andExpect(status().isOk()));

        // then
        assertThat(listMany).isEqualTo(listOne);
        assertThat(countsMany).isEqualTo(countsOne);
    }
}
