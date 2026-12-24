package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.orderDetail;
import static org.assertj.core.api.Assertions.assertThat;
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
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The Buyer's Order detail (order-lifecycle ticket 03, stories 14–16; NFR 2, 3, 11). */
@IntegrationTest
@AutoConfigureMockMvc
class BuyerOrderDetailIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    BuyerOrderDetailIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private String detailJson(Tokens buyer, UUID order) throws Exception {
        return mvc.perform(orderDetail(buyer, order))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static String withoutInstance(String problem) {
        return problem.replaceAll("\"instance\":\"[^\"]*\"", "");
    }

    @Test
    @DisplayName("Story 14 / NFR 3: the detail has exactly its fields, with only the placed time set")
    void detailHasEveryField() throws Exception {
        // given: 2 × 100000
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 2);
        String checkout = OrderSupport.checkoutOk(mvc, buyer, OrderSupport.address(mvc, buyer));
        UUID order = UUID.fromString(JsonPath.read(checkout, "$.orders[0].id"));

        // when
        String body = detailJson(buyer, order);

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
                .containsEntry("status", "AWAITING_CONFIRMATION")
                .containsEntry("placedAt", JsonPath.read(checkout, "$.placedAt"))
                .containsEntry("confirmedAt", null)
                .containsEntry("shippedAt", null)
                .containsEntry("completedAt", null)
                .containsEntry("cancelledAt", null)
                .containsEntry("cancelledBy", null)
                .containsEntry("cancelReason", null)
                .containsEntry("cancelNote", null)
                .containsEntry("carrierName", null)
                .containsEntry("trackingNumber", null);
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.shop"))
                .containsOnlyKeys("id", "name", "slug")
                .containsEntry("id", JsonPath.read(checkout, "$.orders[0].shopId"));
        assertThat(JsonPath.<String>read(body, "$.merchandiseTotal.amount")).isEqualTo("200000");
        assertThat(JsonPath.<String>read(body, "$.shippingFee.amount")).isEqualTo("30000");
        assertThat(JsonPath.<String>read(body, "$.payableTotal.amount")).isEqualTo("230000");
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.recipient"))
                .containsOnly(
                        Map.entry("name", OrderSupport.RECIPIENT),
                        Map.entry("phone", OrderSupport.PHONE),
                        Map.entry("addressLine", OrderSupport.LINE));
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.payment"))
                .containsOnly(Map.entry("method", "COD"), Map.entry("status", "UNPAID"));
        assertThat(JsonPath.<Object>read(body, "$.items")).isEqualTo(JsonPath.read(checkout, "$.orders[0].items"));
    }

    @Test
    @DisplayName("Story 15 / NFR 2: another Buyer's Order answers the same 404 ORDER_NOT_FOUND as an unknown ID")
    void otherBuyersOrderAnswersLikeUnknown() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens owner = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, owner, listed.variant(), 1);
        UUID order = OrderSupport.placeOne(mvc, owner, OrderSupport.address(mvc, owner));
        Tokens stranger = OrderSupport.verifiedBuyer(mvc, db);

        // when
        String theirs = mvc.perform(orderDetail(stranger, order))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(orderDetail(stranger, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(withoutInstance(theirs)).isEqualTo(withoutInstance(unknown));
    }

    @Test
    @DisplayName("Story 16: editing the Address, the Variant's price and the Product's name leaves the Order as it was")
    void laterEditsDontChangeTheOrder() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID image = images.confirmedJpeg(seller);
        Listed listed = CartSupport.withVariants(mvc, seller, image, 1);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID order = OrderSupport.placeOne(mvc, buyer, address);
        String before = detailJson(buyer, order);

        // when
        mvc.perform(put("/api/v1/me/addresses/" + address)
                        .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientName":"Tran Thi B","phone":"0912345678","line":"99 Hai Ba Trung, District 3, HCMC"}"""))
                .andExpect(status().isOk());
        CartSupport.replaceVariant(mvc, listed, 0, "250000", 3);
        mvc.perform(put("/api/v1/seller/products/" + listed.product())
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Renamed","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, image)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"));
        mvc.perform(CartSupport.add(buyer, listed.variant(), 1));
        assertThat(JsonPath.<String>read(CartSupport.cartJson(mvc, buyer), "$.shops[0].items[0].unitPrice.amount"))
                .isEqualTo("250000");

        // then
        assertThat(detailJson(buyer, order)).isEqualTo(before);
        assertThat(JsonPath.<String>read(before, "$.recipient.name")).isEqualTo(OrderSupport.RECIPIENT);
        assertThat(JsonPath.<String>read(before, "$.items[0].unitPrice.amount")).isEqualTo("100000");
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
        int forSmall =
                QueryCounter.count(() -> mvc.perform(orderDetail(buyer, small)).andExpect(status().isOk()));
        int forLarge =
                QueryCounter.count(() -> mvc.perform(orderDetail(buyer, large)).andExpect(status().isOk()));

        // then
        assertThat(forLarge).isEqualTo(forSmall);
    }
}
