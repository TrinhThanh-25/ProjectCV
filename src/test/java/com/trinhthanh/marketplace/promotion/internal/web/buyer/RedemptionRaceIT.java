package com.trinhthanh.marketplace.promotion.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.idOf;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopBody;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopCreate;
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

/**
 * N Buyers check out together with the last M uses of one Shop voucher (vouchers NFR 7; contended write: the guarded
 * {@code used_count} increment and the unique {@code (voucher_id, user_id)}). N is above M, so some arrive after the
 * limit is reached (ADR-0029).
 */
@IntegrationTest
@AutoConfigureMockMvc
class RedemptionRaceIT {

    private static final int USES = 2;
    private static final int BUYERS = 5;

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    RedemptionRaceIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    /** A Shop voucher with {@link #USES} uses, and {@link #BUYERS} Buyers with it applied, racing to check out. */
    private List<MockHttpServletResponse> race(UUID[] voucherOut) throws Exception {
        Listed shop = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, shop, 0, 50);
        Instant now = clock.instant();
        UUID voucher = idOf(
                mvc,
                shopCreate(
                        shop.seller(),
                        shopBody(newCode(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(1)))
                                .replace("\"usageLimit\":100", "\"usageLimit\":" + USES)));
        voucherOut[0] = voucher;
        List<Callable<MockHttpServletResponse>> checkouts = new ArrayList<>();
        for (int i = 0; i < BUYERS; i++) {
            Shopper shopper = RedemptionSupport.shopper(mvc, db, shop, 1);
            RedemptionSupport.applyShopVoucher(mvc, shopper, voucher);
            checkouts.add(() -> mvc.perform(OrderSupport.checkout(shopper.buyer(), shopper.address()))
                    .andReturn()
                    .getResponse());
        }
        return RaceSupport.raceAll(checkouts);
    }

    @Test
    @DisplayName("NFR 7: N Buyers racing for the last M uses give M Redemptions, and the others are refused whole")
    void lastUsesGoToM() throws Exception {
        UUID[] voucher = new UUID[1];

        List<MockHttpServletResponse> responses = race(voucher);

        assertThat(responses.stream().filter(r -> r.getStatus() == 201)).hasSize(USES);
        for (MockHttpServletResponse response : responses) {
            if (response.getStatus() != 201) {
                assertThat(response.getStatus()).isEqualTo(422);
                assertThat(response.getContentAsString()).contains("ORDER_VOUCHER_INELIGIBLE");
            }
        }
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from voucher_redemptions where voucher_id = ?::uuid",
                        voucher[0].toString()))
                .isEqualTo(USES);
        // a refused checkout rolled back its Order, so the Orders are exactly the Redemptions
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(USES);
    }

    @Test
    @DisplayName("NFR 7: used_count never exceeds the limit, whatever the interleaving")
    void usedCountNeverExceedsLimit() throws Exception {
        UUID[] voucher = new UUID[1];

        race(voucher);

        assertThat(IdentityDb.count(jdbc, "select used_count from vouchers where id = ?::uuid", voucher[0].toString()))
                .isEqualTo(USES);
    }
}
