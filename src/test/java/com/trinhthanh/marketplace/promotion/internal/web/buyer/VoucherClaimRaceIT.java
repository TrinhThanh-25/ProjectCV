package com.trinhthanh.marketplace.promotion.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.claim;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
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

/** Parallel Claims of one voucher by one Buyer (vouchers ticket 04; contended write: the unique pair decides). */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherClaimRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final TestClock clock;

    VoucherClaimRaceIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    @Test
    @DisplayName("Four parallel Claims of one voucher by one Buyer: one 201, three 200, one row")
    void parallelClaimsLeaveOneRow() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        String code = VoucherSupport.newCode();
        mvc.perform(VoucherSupport.create(admin, body("CODE_ONLY", code, now, now.plus(Duration.ofDays(7)))));
        Tokens buyer = AuthSupport.registerMobile(mvc);

        List<Integer> statuses = RaceSupport.raceAll(
                4,
                () -> mvc.perform(claim(buyer, code)).andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(201, 200, 200, 200);
        assertThat(jdbc.queryForObject(
                        "select count(*) from voucher_claims c join vouchers v on v.id = c.voucher_id where v.code = ?",
                        Integer.class,
                        code))
                .isEqualTo(1);
    }
}
