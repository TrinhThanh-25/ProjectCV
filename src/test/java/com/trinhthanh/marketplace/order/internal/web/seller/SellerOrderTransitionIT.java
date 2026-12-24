package com.trinhthanh.marketplace.order.internal.web.seller;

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
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Order confirmation and Shipping (order-lifecycle ticket 05, stories 21–24). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerOrderTransitionIT {

    private static final String CARRIER_AND_TRACKING = """
            {"carrierName":"GHN","trackingNumber":"TRK-1"}""";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    SellerOrderTransitionIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private String detail(Tokens seller, UUID order) throws Exception {
        return mvc.perform(sellerOrderDetail(seller, order))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private void confirmed(Tokens seller, UUID order) throws Exception {
        mvc.perform(sellerConfirm(seller, order)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Story 21: confirm answers 204 and the detail shows CONFIRMED with its time")
    void confirmMovesToConfirmed() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 1);

        confirmed(listed.seller(), order);

        String body = detail(listed.seller(), order);
        assertThat(JsonPath.<String>read(body, "$.status")).isEqualTo("CONFIRMED");
        assertThat(JsonPath.<String>read(body, "$.confirmedAt")).isNotNull();
        assertThat(JsonPath.<Object>read(body, "$.shippedAt")).isNull();
    }

    @Test
    @DisplayName(
            "Story 22: ship answers 204 and the detail shows SHIPPED, its time, the carrier and the tracking number")
    void shipStoresCarrierAndTracking() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 1);
        confirmed(listed.seller(), order);

        mvc.perform(sellerShip(listed.seller(), order, CARRIER_AND_TRACKING)).andExpect(status().isNoContent());

        String body = detail(listed.seller(), order);
        assertThat(JsonPath.<String>read(body, "$.status")).isEqualTo("SHIPPED");
        assertThat(JsonPath.<String>read(body, "$.shippedAt")).isNotNull();
        assertThat(JsonPath.<String>read(body, "$.carrierName")).isEqualTo("GHN");
        assertThat(JsonPath.<String>read(body, "$.trackingNumber")).isEqualTo("TRK-1");
    }

    @Test
    @DisplayName("Story 22: ship with an empty body or none at all is allowed, and a value over 100 characters is 400")
    void shipWithoutDetailsIsAllowed() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        UUID empty = OrderSupport.placedOrder(mvc, db, listed, 1);
        UUID none = OrderSupport.placedOrder(mvc, db, listed, 1);
        UUID tooLong = OrderSupport.placedOrder(mvc, db, listed, 1);
        for (UUID order : new UUID[] {empty, none, tooLong}) {
            confirmed(listed.seller(), order);
        }

        mvc.perform(sellerShip(listed.seller(), empty, "{}")).andExpect(status().isNoContent());
        mvc.perform(sellerShip(listed.seller(), none, null)).andExpect(status().isNoContent());
        mvc.perform(sellerShip(listed.seller(), tooLong, """
                        {"trackingNumber":"%s"}""".formatted("x".repeat(101))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        assertThat(JsonPath.<String>read(detail(listed.seller(), empty), "$.status"))
                .isEqualTo("SHIPPED");
        String shipped = detail(listed.seller(), none);
        assertThat(JsonPath.<String>read(shipped, "$.status")).isEqualTo("SHIPPED");
        assertThat(JsonPath.<Object>read(shipped, "$.carrierName")).isNull();
        assertThat(JsonPath.<String>read(detail(listed.seller(), tooLong), "$.status"))
                .isEqualTo("CONFIRMED");
    }

    @Test
    @DisplayName("Story 23: shipping lowers On-hand by the Order's quantity and leaves available unchanged")
    void shippingLowersOnHand() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);
        String variant = listed.variant().toString();
        assertThat(IdentityDb.count(
                        jdbc, "select available + reserved from stocks where variant_id = ?::uuid", variant))
                .isEqualTo(5);
        confirmed(listed.seller(), order);

        mvc.perform(sellerShip(listed.seller(), order, CARRIER_AND_TRACKING)).andExpect(status().isNoContent());

        assertThat(IdentityDb.count(
                        jdbc, "select available + reserved from stocks where variant_id = ?::uuid", variant))
                .isEqualTo(3);
        assertThat(IdentityDb.count(jdbc, "select available from stocks where variant_id = ?::uuid", variant))
                .isEqualTo(3);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from reservations where order_id = ?::uuid and status = 'COMMITTED'",
                        order.toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Story 24: ship before confirm is 409 ORDER_INVALID_TRANSITION, and confirm after ship is too")
    void shipBeforeConfirmIs409() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        UUID unconfirmed = OrderSupport.placedOrder(mvc, db, listed, 1);
        UUID shipped = OrderSupport.placedOrder(mvc, db, listed, 1);
        confirmed(listed.seller(), shipped);
        mvc.perform(sellerShip(listed.seller(), shipped, null)).andExpect(status().isNoContent());

        mvc.perform(sellerShip(listed.seller(), unconfirmed, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_INVALID_TRANSITION"));
        mvc.perform(sellerConfirm(listed.seller(), shipped))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_INVALID_TRANSITION"));

        assertThat(JsonPath.<String>read(detail(listed.seller(), unconfirmed), "$.status"))
                .isEqualTo("AWAITING_CONFIRMATION");
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from reservations where order_id = ?::uuid and status = 'ACTIVE'",
                        unconfirmed.toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Story 24: a repeated confirm or ship is 204 and keeps the first values and one commit")
    void repeatedShipIs204AndKeepsFirstValues() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);
        confirmed(listed.seller(), order);
        confirmed(listed.seller(), order);
        mvc.perform(sellerShip(listed.seller(), order, CARRIER_AND_TRACKING)).andExpect(status().isNoContent());
        String first = detail(listed.seller(), order);

        mvc.perform(sellerShip(listed.seller(), order, """
                        {"carrierName":"VTP","trackingNumber":"TRK-2"}""")).andExpect(status().isNoContent());

        String after = detail(listed.seller(), order);
        assertThat(JsonPath.<String>read(after, "$.carrierName")).isEqualTo("GHN");
        assertThat(JsonPath.<String>read(after, "$.trackingNumber")).isEqualTo("TRK-1");
        assertThat(JsonPath.<String>read(after, "$.shippedAt")).isEqualTo(JsonPath.<String>read(first, "$.shippedAt"));
        assertThat(IdentityDb.count(
                        jdbc,
                        "select available + reserved from stocks where variant_id = ?::uuid",
                        listed.variant().toString()))
                .isEqualTo(3);
    }

    @Test
    @DisplayName("Another Shop's Order and an unknown one answer the same 404 ORDER_NOT_FOUND, and nothing changes")
    void otherShopsOrderIs404() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 1);
        Tokens stranger = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());

        String theirs = mvc.perform(sellerConfirm(stranger, order))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(sellerConfirm(stranger, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();
        mvc.perform(sellerShip(stranger, order, null)).andExpect(status().isNotFound());

        assertThat(theirs.replaceAll("\"instance\":\"[^\"]*\"", ""))
                .isEqualTo(unknown.replaceAll("\"instance\":\"[^\"]*\"", ""));
        assertThat(JsonPath.<String>read(detail(listed.seller(), order), "$.status"))
                .isEqualTo("AWAITING_CONFIRMATION");
    }
}
