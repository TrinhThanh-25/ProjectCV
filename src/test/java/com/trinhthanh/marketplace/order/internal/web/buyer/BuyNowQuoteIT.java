package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyNow;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyNowQuote;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.idOf;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopBody;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopCreate;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.withMinSpend;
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
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The buy-now quote (buy-now ticket 02, stories 12-15; NFR 1, 2, 3, 7). A Variant costs 100000 VND, shipping 30000. */
@IntegrationTest
@AutoConfigureMockMvc
class BuyNowQuoteIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    BuyNowQuoteIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Listed shop(int onHand) throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, onHand);
        return listed;
    }

    private String shopBodyNow() {
        Instant now = clock.instant();
        return shopBody(newCode(), now.minus(DAY), now.plus(DAY));
    }

    private UUID shopVoucher(Tokens seller, String body) throws Exception {
        return idOf(mvc, shopCreate(seller, body));
    }

    private UUID platformVoucher(String kind) throws Exception {
        Instant now = clock.instant();
        return idOf(
                mvc,
                VoucherSupport.create(
                        AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail()),
                        body(kind, newCode(), now.minus(DAY), now.plus(DAY))));
    }

    private void assertRefused(MockHttpServletRequestBuilder request, int status, String code) throws Exception {
        mvc.perform(request)
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));
    }

    @Test
    @DisplayName("Story 12, NFR 4: the quote's amounts equal the checkout's, with both vouchers")
    void amountsMatchTheCheckout() throws Exception {
        Listed listed = shop(5);
        UUID shopVoucher = shopVoucher(listed.seller(), shopBodyNow());
        UUID platformVoucher = platformVoucher("GLOBAL");
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // 200000 less 10% (20000), then 10% of the remaining 180000 (18000), plus 30000
        mvc.perform(buyNowQuote(buyer, listed.variant(), 2, shopVoucher, platformVoucher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.variantId").value(listed.variant().toString()))
                .andExpect(jsonPath("$.item.quantity").value(2))
                .andExpect(jsonPath("$.item.availableQuantity").value(5))
                .andExpect(jsonPath("$.item.lineTotal.amount").value("200000"))
                .andExpect(jsonPath("$.item.purchasable").value(true))
                .andExpect(jsonPath("$.shop.id").isNotEmpty())
                .andExpect(jsonPath("$.shopVoucher.voucherId").value(shopVoucher.toString()))
                .andExpect(jsonPath("$.platformVoucher.voucherId").value(platformVoucher.toString()))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("200000"))
                .andExpect(jsonPath("$.shopDiscount.amount").value("20000"))
                .andExpect(jsonPath("$.platformDiscount.amount").value("18000"))
                .andExpect(jsonPath("$.shippingFee.amount").value("30000"))
                .andExpect(jsonPath("$.payableTotal.amount").value("192000"));
        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 2, shopVoucher, platformVoucher))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orders[0].merchandiseTotal.amount").value("200000"))
                .andExpect(jsonPath("$.orders[0].shopDiscount.amount").value("20000"))
                .andExpect(jsonPath("$.orders[0].platformDiscount.amount").value("18000"))
                .andExpect(jsonPath("$.orders[0].shippingFee.amount").value("30000"))
                .andExpect(jsonPath("$.orders[0].payableTotal.amount").value("192000"));
    }

    @Test
    @DisplayName("Story 13: an out-of-stock Variant and an over-quantity are flagged, with every amount 0")
    void outOfStockIsFlagged() throws Exception {
        Listed listed = shop(0);
        Listed few = shop(3);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        mvc.perform(buyNowQuote(buyer, listed.variant(), 1, null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.purchasable").value(false))
                .andExpect(jsonPath("$.item.unavailableReason").value("OUT_OF_STOCK"))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("0"))
                .andExpect(jsonPath("$.payableTotal.amount").value("0"));
        mvc.perform(buyNowQuote(buyer, few.variant(), 4, null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.unavailableReason").value("EXCEEDS_STOCK"))
                .andExpect(jsonPath("$.item.availableQuantity").value(3))
                .andExpect(jsonPath("$.shopDiscount.amount").value("0"))
                .andExpect(jsonPath("$.platformDiscount.amount").value("0"))
                .andExpect(jsonPath("$.payableTotal.amount").value("0"));
    }

    @Test
    @DisplayName("Story 13: a voucher below its minimum spend is flagged, not refused")
    void ineligibleVoucherIsFlagged() throws Exception {
        Listed listed = shop(5);
        UUID voucher = shopVoucher(listed.seller(), withMinSpend(shopBodyNow(), "500000"));
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        mvc.perform(buyNowQuote(buyer, listed.variant(), 1, voucher, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shopVoucher.applicable").value(false))
                .andExpect(jsonPath("$.shopVoucher.reason").value("PROMOTION_MIN_SPEND_NOT_MET"))
                .andExpect(jsonPath("$.shopVoucher.savings.amount").value("0"))
                .andExpect(jsonPath("$.shopDiscount.amount").value("0"))
                .andExpect(jsonPath("$.payableTotal.amount").value("130000"));
    }

    @Test
    @DisplayName("Story 14: the Shop's vouchers and the Buyer's wallet are listed with their savings")
    void listsShopVouchersAndWallet() throws Exception {
        Listed listed = shop(5);
        UUID shopVoucher = shopVoucher(listed.seller(), shopBodyNow());
        UUID platformVoucher = platformVoucher("GLOBAL");
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        mvc.perform(buyNowQuote(buyer, listed.variant(), 2, null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shopVouchers[?(@.voucherId == '%s')].savings.amount".formatted(shopVoucher))
                        .value("20000"))
                .andExpect(jsonPath("$.wallet[?(@.voucherId == '%s')].savings.amount".formatted(platformVoucher))
                        .value("20000"))
                .andExpect(jsonPath("$.shopVoucher").doesNotExist())
                .andExpect(jsonPath("$.platformVoucher").doesNotExist());
    }

    @Test
    @DisplayName("Story 15: the Shop's owner quoting its own Variant is 422 ORDER_OWN_PRODUCT")
    void ownShopIs422() throws Exception {
        Listed listed = shop(5);

        assertRefused(buyNowQuote(listed.seller(), listed.variant(), 1, null, null), 422, "ORDER_OWN_PRODUCT");
    }

    @Test
    @DisplayName("Story 15: an unknown Variant is 422 ORDER_ITEMS_UNAVAILABLE with only its ID and reason")
    void unknownVariantIs422() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID unknown = UUID.randomUUID();

        mvc.perform(buyNowQuote(buyer, unknown, 1, null, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ITEMS_UNAVAILABLE"))
                .andExpect(jsonPath("$.items[0].variantId").value(unknown.toString()))
                .andExpect(jsonPath("$.items[0].reason").value("PRODUCT_UNAVAILABLE"));
    }

    @Test
    @DisplayName("Refusal order: an unknown Variant with a Shop voucher ID is 422, never 404")
    void unknownVariantWithShopVoucherIs422() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        assertRefused(
                buyNowQuote(buyer, UUID.randomUUID(), 1, UUID.randomUUID(), null), 422, "ORDER_ITEMS_UNAVAILABLE");
    }

    @Test
    @DisplayName("Story 15, NFR 2: an unknown or wrong-scope voucher ID is 404 PROMOTION_VOUCHER_NOT_FOUND")
    void wrongScopeVoucherIs404() throws Exception {
        Listed listed = shop(5);
        Listed other = shop(5);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID platform = platformVoucher("GLOBAL");
        UUID mine = shopVoucher(listed.seller(), shopBodyNow());
        UUID others = shopVoucher(other.seller(), shopBodyNow());

        for (UUID shopId : new UUID[] {UUID.randomUUID(), platform, others}) {
            assertRefused(buyNowQuote(buyer, listed.variant(), 1, shopId, null), 404, "PROMOTION_VOUCHER_NOT_FOUND");
        }
        for (UUID platformId : new UUID[] {UUID.randomUUID(), mine}) {
            assertRefused(
                    buyNowQuote(buyer, listed.variant(), 1, null, platformId), 404, "PROMOTION_VOUCHER_NOT_FOUND");
        }
    }

    @Test
    @DisplayName("Story 15, NFR 1: a hidden Product is refused and the answer carries no Product data")
    void hiddenProductRevealsNothing() throws Exception {
        Listed listed = shop(5);
        CartSupport.productAction(mvc, listed, "hide");
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        String answer = mvc.perform(buyNowQuote(buyer, listed.variant(), 1, null, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ITEMS_UNAVAILABLE"))
                .andExpect(jsonPath("$.items[0].reason").value("PRODUCT_UNAVAILABLE"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(answer).doesNotContain("productName", "unitPrice", "Áo");
    }

    @Test
    @DisplayName("Story 15, NFR 1: a deactivated Shop is refused and the answer carries no Product data")
    void inactiveShopRevealsNothing() throws Exception {
        Listed listed = shop(5);
        CartSupport.deactivateShop(mvc, listed.seller());
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        String answer = mvc.perform(buyNowQuote(buyer, listed.variant(), 1, null, null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ITEMS_UNAVAILABLE"))
                .andExpect(jsonPath("$.items[0].reason").value("SHOP_UNAVAILABLE"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(answer).doesNotContain("productName", "unitPrice", "Áo");
    }

    @Test
    @DisplayName("NFR 1: a Buyer with an unverified email may quote")
    void unverifiedEmailMayQuote() throws Exception {
        Listed listed = shop(5);
        Tokens unverified = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        mvc.perform(buyNowQuote(unverified, listed.variant(), 1, null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payableTotal.amount").value("130000"));
    }

    @Test
    @DisplayName("NFR 3: a quantity below 1, is 400 VALIDATION_FAILED, a missing parameter 400 MALFORMED_REQUEST")
    void quantityBelowOneIs400() throws Exception {
        Listed listed = shop(5);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        assertRefused(buyNowQuote(buyer, listed.variant(), 0, null, null), 400, "VALIDATION_FAILED");
        assertRefused(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                OrderSupport.CHECKOUTS + "/buy-now-quote")
                        .header("Authorization", buyer.bearer()),
                400,
                "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("NFR 7: the quote takes the same number of queries for a few vouchers and for many")
    void queryCountIsFixed() throws Exception {
        Listed listed = shop(5);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID first = shopVoucher(listed.seller(), shopBodyNow());
        platformVoucher("GLOBAL");
        int few = QueryCounter.count(() -> mvc.perform(buyNowQuote(buyer, listed.variant(), 2, first, null))
                .andExpect(status().isOk()));
        for (int i = 0; i < 4; i++) {
            shopVoucher(listed.seller(), shopBodyNow());
            platformVoucher("GLOBAL");
        }
        UUID chosen = shopVoucher(listed.seller(), shopBodyNow());

        int many = QueryCounter.count(() -> {
            String json = mvc.perform(buyNowQuote(buyer, listed.variant(), 2, chosen, null))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(JsonPath.<java.util.List<?>>read(json, "$.shopVouchers")).hasSize(6);
            assertThat(JsonPath.<java.util.List<?>>read(json, "$.wallet")).hasSizeGreaterThanOrEqualTo(5);
        });

        assertThat(many).isEqualTo(few);
    }
}
