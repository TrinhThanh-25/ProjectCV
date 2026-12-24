package com.trinhthanh.marketplace.order.internal.web.admin;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Admin's Order reads (order-lifecycle ticket 10, stories 36, 37; NFR 1, 5, 11). */
@IntegrationTest
@AutoConfigureMockMvc
class AdminOrderIT {

    private static final String ORDERS = "/api/v1/admin/orders";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    AdminOrderIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private UUID place(Tokens buyer, Listed listed, UUID address) throws Exception {
        addOk(mvc, buyer, listed.variant(), 1);
        UUID order = OrderSupport.placeOne(mvc, buyer, address);
        clock.advance(Duration.ofMinutes(1));
        return order;
    }

    private UUID idOf(String column, UUID order) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select " + column + " from orders where id = ?", UUID.class, order));
    }

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, Tokens user) {
        return request.header(HttpHeaders.AUTHORIZATION, user.bearer());
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private List<String> ids(Tokens admin, String query) throws Exception {
        String body = mvc.perform(as(get(ORDERS + "?" + query), admin))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$.content[*].id");
    }

    @Test
    @DisplayName("Story 36: every Order, filtered by status, Shop and Buyer, newest first")
    void listsEveryOrderWithFilters() throws Exception {
        // given: two Shops, two Buyers
        Listed shopA = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, shopA, 0, 10);
        Listed shopB = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, shopB, 0, 10);
        Tokens buyer1 = OrderSupport.verifiedBuyer(mvc, db);
        Tokens buyer2 = OrderSupport.verifiedBuyer(mvc, db);
        UUID address1 = OrderSupport.address(mvc, buyer1);
        UUID address2 = OrderSupport.address(mvc, buyer2);
        UUID a1 = place(buyer1, shopA, address1);
        UUID b1 = place(buyer1, shopB, address1);
        UUID a2 = place(buyer2, shopA, address2);
        jdbc.update("update orders set status = 'SHIPPED' where id = ?", b1);
        UUID expired = place(buyer2, shopB, address2);
        OrderFixtures.expired(jdbc, expired);
        UUID shopAId = idOf("shop_id", a1);
        UUID buyer1Id = idOf("buyer_id", a1);
        Tokens admin = admin();

        // when / then
        assertThat(ids(admin, "size=100"))
                .containsSubsequence(expired.toString(), a2.toString(), b1.toString(), a1.toString());
        assertThat(ids(admin, "status=SHIPPED&buyerId=" + buyer1Id)).containsExactly(b1.toString());
        assertThat(ids(admin, "status=EXPIRED&buyerId=" + buyer1Id)).isEmpty();
        assertThat(ids(admin, "shopId=" + shopAId)).containsExactly(a2.toString(), a1.toString());
        assertThat(ids(admin, "buyerId=" + buyer1Id)).containsExactly(b1.toString(), a1.toString());
        assertThat(ids(admin, "status=EXPIRED&shopId=" + shopAId)).isEmpty();
    }

    @Test
    @DisplayName("Story 37: the detail of any Order, whatever its status, carries the Buyer's ID")
    void detailHasBuyerId() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID order = place(buyer, listed, OrderSupport.address(mvc, buyer));
        OrderFixtures.expired(jdbc, order);
        UUID buyerId = idOf("buyer_id", order);

        // when / then
        mvc.perform(as(get(ORDERS + "/" + order), admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(order.toString()))
                .andExpect(jsonPath("$.buyerId").value(buyerId.toString()))
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.items[0].productName").exists());
        mvc.perform(as(get(ORDERS + "/" + UUID.randomUUID()), admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    @DisplayName("Story 37: an Admin has no way to change an Order")
    void noTransitionEndpointExists() throws Exception {
        // given
        Tokens admin = admin();
        UUID order = UUID.randomUUID();

        // when / then
        for (String action : List.of("confirm", "ship", "cancel", "confirm-receipt")) {
            mvc.perform(as(post(ORDERS + "/" + order + "/" + action), admin)).andExpect(status().isNotFound());
        }
    }

    @Test
    @DisplayName("NFR 1: a Buyer and a Seller are 403 on both reads")
    void nonAdminIs403() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // when / then
        for (Tokens user : List.of(buyer, listed.seller())) {
            mvc.perform(as(get(ORDERS), user)).andExpect(status().isForbidden());
            mvc.perform(as(get(ORDERS + "/" + UUID.randomUUID()), user)).andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("NFR 5: size above 100 is 400 VALIDATION_FAILED, and so is an unknown status")
    void sizeAbove100Is400() throws Exception {
        // given
        Tokens admin = admin();

        // when / then
        mvc.perform(as(get(ORDERS + "?size=101"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(as(get(ORDERS + "?status=LOST"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("NFR 11: the number of queries does not grow with the page")
    void queryCountIsFixed() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID first = place(buyer, listed, address);
        Tokens admin = admin();
        UUID buyerId = idOf("buyer_id", first);
        int one = QueryCounter.count(() ->
                mvc.perform(as(get(ORDERS + "?buyerId=" + buyerId), admin)).andExpect(status().isOk()));
        place(buyer, listed, address);
        place(buyer, listed, address);

        // when
        int many = QueryCounter.count(() ->
                mvc.perform(as(get(ORDERS + "?buyerId=" + buyerId), admin)).andExpect(status().isOk()));

        // then
        assertThat(ids(admin, "buyerId=" + buyerId)).hasSize(3);
        assertThat(many).isEqualTo(one);
    }
}
