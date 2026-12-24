package com.trinhthanh.marketplace.order.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyerCancel;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.orderDetail;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerCancel;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerConfirm;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerOrderDetail;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerShip;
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
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Buyer and Seller cancel (order-lifecycle ticket 07, stories 27–30). */
@IntegrationTest
@AutoConfigureMockMvc
class OrderCancelIT {

    private static final String SELLER_REASON = """
            {"reason":"OUT_OF_STOCK","note":"sold out"}""";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    OrderCancelIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private String line(UUID order) {
        return java.util.Objects.requireNonNull(jdbc.queryForObject(
                "select status from payment_lines where order_id = ?::uuid", String.class, order.toString()));
    }

    private int available(Listed listed) {
        return IdentityDb.count(
                jdbc,
                "select available from stocks where variant_id = ?::uuid",
                listed.variant().toString());
    }

    @Test
    @DisplayName(
            "Story 27: a Buyer cancels before confirmation: CANCELLED by BUYER with the reason, line VOIDED, Stock back")
    void buyerCancelsBeforeConfirmation() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.placed(mvc, db, listed, 2);
        assertThat(available(listed)).isEqualTo(3);

        mvc.perform(buyerCancel(placed.buyer(), placed.order(), """
                        {"reason":"CHANGED_MIND","note":"too slow"}""")).andExpect(status().isNoContent());

        String body = mvc.perform(orderDetail(placed.buyer(), placed.order()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<String>read(body, "$.status")).isEqualTo("CANCELLED");
        assertThat(JsonPath.<String>read(body, "$.cancelledBy")).isEqualTo("BUYER");
        assertThat(JsonPath.<String>read(body, "$.cancelReason")).isEqualTo("CHANGED_MIND");
        assertThat(JsonPath.<String>read(body, "$.cancelNote")).isEqualTo("too slow");
        assertThat(JsonPath.<String>read(body, "$.cancelledAt")).isNotNull();
        assertThat(JsonPath.<String>read(body, "$.payment.status")).isEqualTo("VOIDED");
        assertThat(available(listed)).isEqualTo(5);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from reservations where order_id = ?::uuid and status = 'RELEASED'",
                        placed.order().toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Story 27: a Buyer may cancel with no body, and a bad reason or a long note is 400")
    void buyerReasonIsOptionalAndChecked() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Placed placed = OrderSupport.placed(mvc, db, listed, 1);

        mvc.perform(buyerCancel(placed.buyer(), placed.order(), """
                        {"reason":"OUT_OF_STOCK"}""")).andExpect(status().isBadRequest());
        mvc.perform(buyerCancel(placed.buyer(), placed.order(), """
                        {"note":"%s"}""".formatted("x".repeat(501))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(buyerCancel(placed.buyer(), placed.order(), null)).andExpect(status().isNoContent());

        String body = mvc.perform(orderDetail(placed.buyer(), placed.order()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<String>read(body, "$.status")).isEqualTo("CANCELLED");
        assertThat(JsonPath.<Object>read(body, "$.cancelReason")).isNull();
    }

    @Test
    @DisplayName("Story 28: a Seller cancels a confirmed Order: CANCELLED by SELLER, Stock back, line VOIDED")
    void sellerCancelsConfirmedOrder() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);
        mvc.perform(sellerConfirm(listed.seller(), order)).andExpect(status().isNoContent());

        mvc.perform(sellerCancel(listed.seller(), order, SELLER_REASON)).andExpect(status().isNoContent());

        String body = mvc.perform(sellerOrderDetail(listed.seller(), order))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<String>read(body, "$.status")).isEqualTo("CANCELLED");
        assertThat(JsonPath.<String>read(body, "$.cancelledBy")).isEqualTo("SELLER");
        assertThat(JsonPath.<String>read(body, "$.cancelReason")).isEqualTo("OUT_OF_STOCK");
        assertThat(line(order)).isEqualTo("VOIDED");
        assertThat(available(listed)).isEqualTo(5);
    }

    @Test
    @DisplayName("Story 28: a Seller cancel without a reason, or with a Buyer-only one, is 400")
    void sellerWithoutReasonIs400() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 1);

        mvc.perform(sellerCancel(listed.seller(), order, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(sellerCancel(listed.seller(), order, """
                        {"reason":"CHANGED_MIND"}""")).andExpect(status().isBadRequest());
        mvc.perform(sellerCancel(listed.seller(), order, null)).andExpect(status().isBadRequest());

        assertThat(line(order)).isEqualTo("UNPAID");
    }

    @Test
    @DisplayName("Story 29: a Buyer cancelling a confirmed Order is 409 ORDER_INVALID_TRANSITION and nothing changes")
    void buyerCancelAfterConfirmIs409() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Placed placed = OrderSupport.placed(mvc, db, listed, 1);
        mvc.perform(sellerConfirm(listed.seller(), placed.order())).andExpect(status().isNoContent());

        mvc.perform(buyerCancel(placed.buyer(), placed.order(), null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_INVALID_TRANSITION"));

        assertThat(line(placed.order())).isEqualTo("UNPAID");
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from reservations where order_id = ?::uuid and status = 'ACTIVE'",
                        placed.order().toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Story 29: a Seller cancelling a shipped Order is 409 ORDER_INVALID_TRANSITION")
    void sellerCancelAfterShipIs409() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 1);
        mvc.perform(sellerConfirm(listed.seller(), order)).andExpect(status().isNoContent());
        mvc.perform(sellerShip(listed.seller(), order, null)).andExpect(status().isNoContent());

        mvc.perform(sellerCancel(listed.seller(), order, SELLER_REASON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_INVALID_TRANSITION"));

        assertThat(JsonPath.<String>read(
                        mvc.perform(sellerOrderDetail(listed.seller(), order))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(),
                        "$.status"))
                .isEqualTo("SHIPPED");
    }

    @Test
    @DisplayName("Story 30: cancelling one Order of a Checkout leaves the other awaiting, reserved and UNPAID")
    void siblingOrdersAreUntouched() throws Exception {
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        CartSupport.addOk(mvc, buyer, first.variant(), 1);
        CartSupport.addOk(mvc, buyer, second.variant(), 1);
        String checkout = OrderSupport.checkoutOk(mvc, buyer, OrderSupport.address(mvc, buyer));
        List<String> ids = JsonPath.read(checkout, "$.orders[*].id");
        UUID cancelled = UUID.fromString(ids.get(0));
        UUID sibling = UUID.fromString(ids.get(1));

        mvc.perform(buyerCancel(buyer, cancelled, null)).andExpect(status().isNoContent());

        assertThat(JsonPath.<String>read(
                        mvc.perform(orderDetail(buyer, sibling))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(),
                        "$.status"))
                .isEqualTo("AWAITING_CONFIRMATION");
        assertThat(line(sibling)).isEqualTo("UNPAID");
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from reservations where order_id = ?::uuid and status = 'ACTIVE'",
                        sibling.toString()))
                .isEqualTo(1);
        assertThat(line(cancelled)).isEqualTo("VOIDED");
    }

    @Test
    @DisplayName("Another Buyer's or Shop's Order and an unknown one are 404 ORDER_NOT_FOUND, and nothing changes")
    void othersOrderIs404() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Placed placed = OrderSupport.placed(mvc, db, listed, 1);
        Tokens otherBuyer = OrderSupport.verifiedBuyer(mvc, db);
        Tokens otherSeller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());

        mvc.perform(buyerCancel(otherBuyer, placed.order(), null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        mvc.perform(buyerCancel(otherBuyer, UUID.randomUUID(), null)).andExpect(status().isNotFound());
        mvc.perform(sellerCancel(otherSeller, placed.order(), SELLER_REASON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));

        assertThat(line(placed.order())).isEqualTo("UNPAID");
        assertThat(JsonPath.<String>read(
                        mvc.perform(orderDetail(placed.buyer(), placed.order()))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(),
                        "$.status"))
                .isEqualTo("AWAITING_CONFIRMATION");
    }
}
