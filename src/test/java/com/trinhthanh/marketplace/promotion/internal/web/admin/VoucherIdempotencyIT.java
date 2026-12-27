package com.trinhthanh.marketplace.promotion.internal.web.admin;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The optional Idempotency-Key on Platform voucher create (vouchers ticket 01, NFR 9). */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final TestClock clock;

    VoucherIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    @Test
    @DisplayName("NFR 9: a create replayed under one key answers the same 201 and keeps one voucher")
    void adminCreateReplays() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        String code = VoucherSupport.newCode();
        MockHttpServletRequestBuilder request = keyed(
                VoucherSupport.create(admin, VoucherSupport.body("GLOBAL", code, now, now.plus(Duration.ofDays(7)))),
                "voucher-create");

        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);

        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(jdbc.queryForObject("select count(*) from vouchers where code = ?", Integer.class, code))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("NFR 9: a Seller's create replayed under one key answers the same 201 and keeps one voucher")
    void sellerCreateReplays() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        String code = VoucherSupport.newCode();
        MockHttpServletRequestBuilder request = keyed(
                VoucherSupport.shopCreate(seller, VoucherSupport.shopBody(code, now, now.plus(Duration.ofDays(7)))),
                "shop-voucher-create");

        MockHttpServletResponse first = response(mvc, request);
        MockHttpServletResponse second = response(mvc, request);

        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(second)).isEqualTo(seen(first));
        assertThat(jdbc.queryForObject("select count(*) from vouchers where code = ?", Integer.class, code))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("NFR 9: one key with another body is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void payloadMismatchIs422() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        Instant until = now.plus(Duration.ofDays(7));
        String key = "voucher-mismatch";
        response(
                mvc,
                keyed(
                        VoucherSupport.create(
                                admin, VoucherSupport.body("GLOBAL", VoucherSupport.newCode(), now, until)),
                        key));

        MockHttpServletResponse other = response(
                mvc,
                keyed(
                        VoucherSupport.create(
                                admin, VoucherSupport.body("GLOBAL", VoucherSupport.newCode(), now, until)),
                        key));

        assertThat(other.getStatus()).isEqualTo(422);
        assertThat((String) JsonPath.read(other.getContentAsString(), "$.code"))
                .isEqualTo("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
    }
}
