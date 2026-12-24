package com.trinhthanh.marketplace.order.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerOrderDetail;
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
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The Seller's Order detail (order-lifecycle ticket 04, stories 19, 20; NFR 2, 3, 11). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerOrderDetailIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    SellerOrderDetailIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private static String withoutInstance(String problem) {
        return problem.replaceAll("\"instance\":\"[^\"]*\"", "");
    }

    @Test
    @DisplayName("Story 19 / NFR 3: the detail has the recipient copy, items and totals, and no Buyer ID or email")
    void detailHasRecipientCopy() throws Exception {
        // given: 2 × 100000
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 2);
        String checkout = OrderSupport.checkoutOk(mvc, buyer, OrderSupport.address(mvc, buyer));
        UUID order = UUID.fromString(JsonPath.read(checkout, "$.orders[0].id"));

        // when
        String body = mvc.perform(sellerOrderDetail(listed.seller(), order))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(JsonPath.<Map<String, Object>>read(body, "$"))
                .containsOnlyKeys(
                        "id",
                        "shop",
                        "status",
                        "merchandiseTotal",
                        "shippingFee",
                        "shopDiscount",
                        "platformDiscount",
                        "shopVoucherCode",
                        "platformVoucherCode",
                        "payableTotal",
                        "recipient",
                        "placedAt",
                        "confirmedAt",
                        "shippedAt",
                        "completedAt",
                        "cancelledAt",
                        "cancelledBy",
                        "cancelReason",
                        "cancelNote",
                        "carrierName",
                        "trackingNumber",
                        "payment",
                        "items")
                .containsEntry("id", order.toString())
                .containsEntry("status", "AWAITING_CONFIRMATION");
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.recipient"))
                .containsOnly(
                        Map.entry("name", OrderSupport.RECIPIENT),
                        Map.entry("phone", OrderSupport.PHONE),
                        Map.entry("addressLine", OrderSupport.LINE));
        assertThat(JsonPath.<String>read(body, "$.payableTotal.amount")).isEqualTo("230000");
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.payment"))
                .containsOnly(Map.entry("method", "COD"), Map.entry("status", "UNPAID"));
        assertThat(JsonPath.<Object>read(body, "$.items")).isEqualTo(JsonPath.read(checkout, "$.orders[0].items"));
    }

    @Test
    @DisplayName("Story 20 / NFR 2: another Shop's Order answers the same 404 ORDER_NOT_FOUND as an unknown ID")
    void otherShopsOrderAnswersLikeUnknown() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID order = OrderSupport.placeOne(mvc, buyer, OrderSupport.address(mvc, buyer));
        Tokens stranger = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());

        // when
        String theirs = mvc.perform(sellerOrderDetail(stranger, order))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(sellerOrderDetail(stranger, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(withoutInstance(theirs)).isEqualTo(withoutInstance(unknown));
    }

    @Test
    @DisplayName("Story 20: an AWAITING_PAYMENT or EXPIRED Order is 404 ORDER_NOT_FOUND")
    void unpaidOrderIs404() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID unpaid = OrderSupport.placeOne(mvc, buyer, address);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID expired = OrderSupport.placeOne(mvc, buyer, address);
        OrderFixtures.awaitingPayment(jdbc, unpaid);
        OrderFixtures.expired(jdbc, expired);

        // when / then: MockMvc asserts on the answer it performs
        for (UUID order : new UUID[] {unpaid, expired}) {
            mvc.perform(sellerOrderDetail(listed.seller(), order))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        }
    }

    @Test
    @DisplayName("NFR 11: the number of queries does not grow with the Order's items")
    void queryCountIsFixed() throws Exception {
        // given: an Order of one item against one of three
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed three = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 3);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        addOk(mvc, buyer, three.variants().get(0), 1);
        UUID small = OrderSupport.placeOne(mvc, buyer, address);
        for (UUID variant : three.variants()) {
            addOk(mvc, buyer, variant, 1);
        }
        UUID large = OrderSupport.placeOne(mvc, buyer, address);

        // when
        int forSmall = QueryCounter.count(
                () -> mvc.perform(sellerOrderDetail(seller, small)).andExpect(status().isOk()));
        int forLarge = QueryCounter.count(
                () -> mvc.perform(sellerOrderDetail(seller, large)).andExpect(status().isOk()));

        // then
        assertThat(forLarge).isEqualTo(forSmall);
    }
}
