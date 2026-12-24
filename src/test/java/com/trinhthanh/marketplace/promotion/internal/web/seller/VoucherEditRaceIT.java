package com.trinhthanh.marketplace.promotion.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopEdit;
import static org.assertj.core.api.Assertions.assertThat;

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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A locked-term edit racing the first Redemption (vouchers NFR 7; contended write: the voucher row the edit locks
 * before it reads {@code used_count}, ADR-0029). It ends with the edit refused, or with the edit first and the
 * Redemption after it, never with the edit applied to a voucher that was already used.
 */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherEditRaceIT {

    private static final int ROUNDS = 4;

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    VoucherEditRaceIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    @Test
    @DisplayName("NFR 7: the edit is refused, or applied before the Redemption, whatever the interleaving")
    void editAgainstFirstRedemption() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Listed shop = CartSupport.listed(mvc, db, images);
            Instant now = clock.instant();
            UUID voucher = VoucherSupport.createShopVoucher(mvc, shop.seller(), now);
            Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 3);
            RedemptionSupport.applyShopVoucher(mvc, shopper, voucher);
            Callable<MockHttpServletResponse> checkout =
                    () -> mvc.perform(OrderSupport.checkout(shopper.buyer(), shopper.address()))
                            .andReturn()
                            .getResponse();
            Callable<MockHttpServletResponse> edit = () -> mvc.perform(shopEdit(
                            shop.seller(),
                            voucher,
                            VoucherSupport.editBody(
                                    "Raced", 20, now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(30)))))
                    .andReturn()
                    .getResponse();

            List<MockHttpServletResponse> done = RaceSupport.raceAll(List.of(checkout, edit));

            int checkoutStatus = done.get(0).getStatus();
            int editStatus = done.get(1).getStatus();
            int used = IdentityDb.count(jdbc, "select used_count from vouchers where id = ?::uuid", voucher.toString());
            String value = IdentityDb.text(
                    jdbc, "select discount_value::text from vouchers where id = ?::uuid", voucher.toString());
            if (editStatus == 409) {
                assertThat(done.get(1).getContentAsString()).contains("PROMOTION_TERMS_LOCKED");
                assertThat(checkoutStatus).isEqualTo(201);
                assertThat(used).isEqualTo(1);
                assertThat(Double.parseDouble(value)).isEqualTo(10.0);
            } else {
                assertThat(editStatus).isEqualTo(200);
                assertThat(Double.parseDouble(value)).isEqualTo(20.0);
                assertThat(used).isEqualTo(checkoutStatus == 201 ? 1 : 0);
            }
        }
    }
}
