package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyNow;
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
import com.trinhthanh.marketplace.testsupport.RedemptionSupport;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport.Shopper;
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

/** Buy now with vouchers (buy-now ticket 01, stories 7-11; NFR 2, 4, 6). A Variant costs 100000 VND, shipping 30000. */
@IntegrationTest
@AutoConfigureMockMvc
class BuyNowVoucherIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    BuyNowVoucherIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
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

    private int count(String table) {
        return IdentityDb.count(jdbc, "select count(*) from " + table);
    }

    private int usedCount(UUID voucher) {
        return IdentityDb.count(jdbc, "select used_count from vouchers where id = ?::uuid", voucher.toString());
    }

    @Test
    @DisplayName("Story 7: the Order carries the shop discount and code, and its payable is net plus shipping")
    void shopVoucherDiscountsTheOrder() throws Exception {
        Listed listed = shop(5);
        String shopBody = shopBodyNow();
        UUID voucher = shopVoucher(listed.seller(), shopBody);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // 200000 less 10% (20000), plus 30000 shipping
        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 2, voucher, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orders[0].shopDiscount.amount").value("20000"))
                .andExpect(jsonPath("$.orders[0].shopVoucherCode").value(JsonPath.<String>read(shopBody, "$.code")))
                .andExpect(jsonPath("$.orders[0].payableTotal.amount").value("210000"));
        assertThat(usedCount(voucher)).isEqualTo(1);
        assertThat(count("voucher_redemptions")).isEqualTo(1);
    }

    @Test
    @DisplayName("Story 8: the whole Platform discount lands on the Order, and the voucher leaves the wallet")
    void platformVoucherDiscountsTheOrder() throws Exception {
        Listed listed = shop(5);
        UUID voucher = platformVoucher("GLOBAL");
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 2, null, voucher))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orders[0].platformDiscount.amount").value("20000"))
                .andExpect(jsonPath("$.platformDiscountTotal.amount").value("20000"))
                .andExpect(jsonPath("$.orders[0].payableTotal.amount").value("210000"));
        mvc.perform(VoucherSupport.wallet(buyer))
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(voucher)).isEmpty());
    }

    @Test
    @DisplayName("Story 9: a voucher that does not qualify is 422 ORDER_VOUCHER_INELIGIBLE with its reason")
    void ineligibleVoucherIs422() throws Exception {
        Listed listed = shop(10);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID minSpend = shopVoucher(listed.seller(), withMinSpend(shopBodyNow(), "500000"));
        UUID usedUp = shopVoucher(listed.seller(), shopBodyNow().replace("\"usageLimit\":100", "\"usageLimit\":1"));
        UUID codeOnly = platformVoucher("CODE_ONLY");
        UUID alreadyUsed = shopVoucher(listed.seller(), shopBodyNow());
        mvc.perform(buyNow(buyer, address, listed.variant(), 1, alreadyUsed, null))
                .andExpect(status().isCreated());
        RedemptionSupport.useShopVoucher(mvc, db, listed, usedUp);
        Instant now = clock.instant();
        UUID expiring =
                shopVoucher(listed.seller(), shopBody(newCode(), now.minus(DAY), now.plus(Duration.ofMinutes(1))));
        clock.advance(Duration.ofMinutes(2));

        assertIneligible(
                buyNow(buyer, address, listed.variant(), 1, minSpend, null), minSpend, "PROMOTION_MIN_SPEND_NOT_MET");
        assertIneligible(
                buyNow(buyer, address, listed.variant(), 1, usedUp, null), usedUp, "PROMOTION_USAGE_EXHAUSTED");
        assertIneligible(
                buyNow(buyer, address, listed.variant(), 1, null, codeOnly),
                codeOnly,
                "PROMOTION_VOUCHER_NOT_IN_WALLET");
        assertIneligible(
                buyNow(buyer, address, listed.variant(), 1, alreadyUsed, null),
                alreadyUsed,
                "PROMOTION_ALREADY_REDEEMED");
        assertIneligible(
                buyNow(buyer, address, listed.variant(), 1, expiring, null), expiring, "PROMOTION_VOUCHER_NOT_ACTIVE");
    }

    private void assertIneligible(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            UUID voucher,
            String reason)
            throws Exception {
        mvc.perform(request)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_VOUCHER_INELIGIBLE"))
                .andExpect(jsonPath("$.voucherId").value(voucher.toString()))
                .andExpect(jsonPath("$.reason").value(reason));
    }

    @Test
    @DisplayName("NFR 6: an ineligible voucher leaves no Checkout, Order, Reservation, Redemption or Payment")
    void ineligibleVoucherLeavesNothing() throws Exception {
        Listed listed = shop(5);
        UUID voucher = shopVoucher(listed.seller(), withMinSpend(shopBodyNow(), "500000"));
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 1, voucher, null))
                .andExpect(status().isUnprocessableContent());

        for (String table : new String[] {"checkouts", "orders", "reservations", "payments", "voucher_redemptions"}) {
            assertThat(count(table)).as(table).isZero();
        }
        assertThat(usedCount(voucher)).isZero();
    }

    @Test
    @DisplayName("Story 10, NFR 2: an unknown or wrong-scope voucher ID is 404 PROMOTION_VOUCHER_NOT_FOUND")
    void wrongScopeVoucherIs404() throws Exception {
        Listed listed = shop(5);
        Listed other = shop(5);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        UUID platform = platformVoucher("GLOBAL");
        UUID mine = shopVoucher(listed.seller(), shopBodyNow());
        UUID others = shopVoucher(other.seller(), shopBodyNow());
        UUID unknown = UUID.randomUUID();

        for (UUID shopId : new UUID[] {unknown, platform, others}) {
            assertNotFound(buyNow(buyer, address, listed.variant(), 1, shopId, null));
        }
        for (UUID platformId : new UUID[] {unknown, mine}) {
            assertNotFound(buyNow(buyer, address, listed.variant(), 1, null, platformId));
        }
        assertThat(count("orders")).isZero();
    }

    private void assertNotFound(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        mvc.perform(request)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_FOUND"));
    }

    @Test
    @DisplayName("Story 11: a Platform voucher applied in the Cart stays applied there, flagged already redeemed")
    void cartKeepsTheRedeemedPlatformVoucher() throws Exception {
        Listed listed = shop(5);
        UUID voucher = platformVoucher("GLOBAL");
        Shopper shopper = RedemptionSupport.shopper(mvc, db, listed, 2);
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, voucher);

        mvc.perform(buyNow(shopper.buyer(), shopper.address(), listed.variant(), 1, null, voucher))
                .andExpect(status().isCreated());

        mvc.perform(getCart(shopper.buyer()))
                .andExpect(jsonPath("$.platformVoucher.voucherId").value(voucher.toString()))
                .andExpect(jsonPath("$.platformVoucher.applicable").value(false))
                .andExpect(jsonPath("$.platformVoucher.reason").value("PROMOTION_ALREADY_REDEEMED"));
    }

    @Test
    @DisplayName("NFR 4: payable is merchandise less both discounts plus shipping")
    void payableIsNetOfDiscountsPlusShipping() throws Exception {
        Listed listed = shop(5);
        UUID shopVoucher = shopVoucher(listed.seller(), shopBodyNow());
        UUID platformVoucher = platformVoucher("GLOBAL");
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);

        // 200000 less 10% (20000), then 10% of the remaining 180000 (18000), plus 30000
        mvc.perform(buyNow(buyer, OrderSupport.address(mvc, buyer), listed.variant(), 2, shopVoucher, platformVoucher))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orders[0].shopDiscount.amount").value("20000"))
                .andExpect(jsonPath("$.orders[0].platformDiscount.amount").value("18000"))
                .andExpect(jsonPath("$.orders[0].payableTotal.amount").value("192000"))
                .andExpect(jsonPath("$.payment.amount.amount").value("192000"));
    }
}
