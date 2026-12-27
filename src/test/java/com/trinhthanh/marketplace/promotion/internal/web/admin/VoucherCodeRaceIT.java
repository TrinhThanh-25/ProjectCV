package com.trinhthanh.marketplace.promotion.internal.web.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Two creates of one code (vouchers ticket 01; contended write: the unique index decides). */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherCodeRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final TestClock clock;

    VoucherCodeRaceIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    @Test
    @DisplayName("Two creates of one code: one 201, one 409, and one voucher")
    void oneCodeTwiceCreatesOnce() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        String code = VoucherSupport.newCode();
        String body = VoucherSupport.body("GLOBAL", code, now, now.plus(Duration.ofDays(7)));

        List<Integer> statuses = RaceSupport.raceAll(
                2,
                () -> mvc.perform(VoucherSupport.create(admin, body))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from vouchers where code = ?", Integer.class, code))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Two creates of one code in one Shop: one 201, one 409, and one voucher")
    void oneShopCodeTwiceCreatesOnce() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        String code = VoucherSupport.newCode();
        String body = VoucherSupport.shopBody(code, now, now.plus(Duration.ofDays(7)));

        List<Integer> statuses = RaceSupport.raceAll(
                2,
                () -> mvc.perform(VoucherSupport.shopCreate(seller, body))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from vouchers where code = ?", Integer.class, code))
                .isEqualTo(1);
    }
}
