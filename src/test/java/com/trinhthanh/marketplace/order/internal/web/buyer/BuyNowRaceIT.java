package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyNow;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport.Shopper;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Buy now under contention (buy-now ticket 01, NFR 5). */
@IntegrationTest
@AutoConfigureMockMvc
class BuyNowRaceIT {

    private static final int BUYERS = 5;
    private static final int UNITS = 2;

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    BuyNowRaceIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    @Test
    @DisplayName("NFR 5: more buy-now Buyers than units never oversell")
    void lastUnitsNeverOversell() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, UNITS);
        List<Callable<MockHttpServletResponse>> buys = new ArrayList<>();
        for (int i = 0; i < BUYERS; i++) {
            Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
            UUID address = OrderSupport.address(mvc, buyer);
            buys.add(() -> mvc.perform(buyNow(buyer, address, listed.variant(), 1))
                    .andReturn()
                    .getResponse());
        }

        List<MockHttpServletResponse> responses = RaceSupport.raceAll(buys);

        assertThat(responses.stream().filter(r -> r.getStatus() == 201)).hasSize(UNITS);
        assertThat(responses.stream().filter(r -> r.getStatus() != 201))
                .allMatch(r -> r.getStatus() == 409 || r.getStatus() == 422);
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(UNITS);
        assertThat(IdentityDb.count(jdbc, "select coalesce(sum(quantity), 0) from reservations"))
                .isEqualTo(UNITS);
    }

    @Test
    @DisplayName("NFR 5: one Buyer's buy now and cart checkout with one Platform voucher end with one Redemption")
    void buyNowAgainstCartCheckoutOnOnePlatformVoucher() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 10);
        Instant now = clock.instant();
        UUID voucher = VoucherSupport.idOf(
                mvc,
                VoucherSupport.create(
                        AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail()),
                        VoucherSupport.body(
                                "GLOBAL",
                                VoucherSupport.newCode(),
                                now.minus(Duration.ofDays(1)),
                                now.plus(Duration.ofDays(1)))));
        Shopper shopper = RedemptionSupport.shopper(mvc, db, listed, 2);
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, voucher);

        List<MockHttpServletResponse> responses = RaceSupport.raceAll(List.<Callable<MockHttpServletResponse>>of(
                () -> mvc.perform(OrderSupport.checkout(shopper.buyer(), shopper.address()))
                        .andReturn()
                        .getResponse(),
                () -> mvc.perform(buyNow(shopper.buyer(), shopper.address(), listed.variant(), 1, null, voucher))
                        .andReturn()
                        .getResponse()));

        assertThat(responses.stream().filter(r -> r.getStatus() == 201)).hasSize(1);
        assertThat(responses.stream().filter(r -> r.getStatus() == 422).count()).isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from voucher_redemptions where voucher_id = ?::uuid",
                        voucher.toString()))
                .isEqualTo(1);
    }
}
