package com.trinhthanh.marketplace.promotion.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.claim;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.wallet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Claim (vouchers ticket 04, stories 17-20; NFR 3). */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherClaimIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final IdentityDb db;
    private final TestClock clock;

    VoucherClaimIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private String codeOnly(Tokens admin, Instant from, Instant until) throws Exception {
        String code = newCode();
        mvc.perform(VoucherSupport.create(admin, body("CODE_ONLY", code, from, until)))
                .andExpect(status().isCreated());
        return code;
    }

    private List<String> walletCodes(Tokens buyer) throws Exception {
        return JsonPath.read(
                mvc.perform(wallet(buyer)).andReturn().getResponse().getContentAsString(), "$[*].code");
    }

    @Test
    @DisplayName("Story 17: a lower-case code is accepted, 201 with the voucher, and only the claimer's wallet has it")
    void claimAddsToWallet() throws Exception {
        Instant now = clock.instant();
        String code = codeOnly(admin(), now.minus(DAY), now.plus(DAY));
        Tokens buyer = AuthSupport.registerMobile(mvc);
        Tokens other = AuthSupport.registerMobile(mvc);
        assertThat(walletCodes(buyer)).doesNotContain(code);

        mvc.perform(claim(buyer, code.toLowerCase(Locale.ROOT)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.usedCount").doesNotExist())
                .andExpect(jsonPath("$.usageLimit").doesNotExist());

        assertThat(walletCodes(buyer)).contains(code);
        assertThat(walletCodes(other)).doesNotContain(code);
    }

    @Test
    @DisplayName("Story 18: a repeated Claim is 200 and leaves one wallet entry")
    void repeatClaimIsNoOp() throws Exception {
        Instant now = clock.instant();
        String code = codeOnly(admin(), now.minus(DAY), now.plus(DAY));
        Tokens buyer = AuthSupport.registerMobile(mvc);

        mvc.perform(claim(buyer, code)).andExpect(status().isCreated());
        mvc.perform(claim(buyer, code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(code));

        assertThat(walletCodes(buyer)).containsOnlyOnce(code);
    }

    @Test
    @DisplayName("Story 19, NFR 3: an unknown code, a shop code and a global code answer equal 404 bodies")
    void wrongCodesLookAlike() throws Exception {
        Instant now = clock.instant();
        Tokens admin = admin();
        String global = newCode();
        mvc.perform(VoucherSupport.create(admin, body("GLOBAL", global, now.minus(DAY), now.plus(DAY))))
                .andExpect(status().isCreated());
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        String shop = newCode();
        mvc.perform(VoucherSupport.shopCreate(seller, VoucherSupport.shopBody(shop, now.minus(DAY), now.plus(DAY))))
                .andExpect(status().isCreated());
        Tokens buyer = AuthSupport.registerMobile(mvc);

        String unknown = notFound(buyer, "NOPE" + UUID.randomUUID().toString().substring(0, 8));

        assertThat(notFound(buyer, shop)).isEqualTo(unknown);
        assertThat(notFound(buyer, global)).isEqualTo(unknown);
    }

    private String notFound(Tokens buyer, String code) throws Exception {
        return mvc.perform(claim(buyer, code))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString()
                .replaceAll("\"instance\":\"[^\"]*\"", "");
    }

    @Test
    @DisplayName("Story 20: an expired or deactivated code-only voucher is 422 PROMOTION_VOUCHER_NOT_ACTIVE")
    void expiredOrDeactivatedIs422() throws Exception {
        Instant now = clock.instant();
        Tokens admin = admin();
        Tokens buyer = AuthSupport.registerMobile(mvc);
        String soon = codeOnly(admin, now.minus(DAY), now.plus(Duration.ofMinutes(1)));
        String gone = newCode();
        String json = mvc.perform(VoucherSupport.create(admin, body("CODE_ONLY", gone, now.minus(DAY), now.plus(DAY))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        mvc.perform(VoucherSupport.deactivate(admin, UUID.fromString(JsonPath.read(json, "$.id"))))
                .andExpect(status().isNoContent());

        mvc.perform(claim(buyer, gone))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_ACTIVE"));
        clock.advance(Duration.ofMinutes(2));
        mvc.perform(claim(buyer, soon))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_ACTIVE"));
    }

    @Test
    @DisplayName("Story 20: an upcoming code-only voucher can be claimed")
    void upcomingCanBeClaimed() throws Exception {
        Instant now = clock.instant();
        String code = codeOnly(admin(), now.plus(DAY), now.plus(Duration.ofDays(5)));
        Tokens buyer = AuthSupport.registerMobile(mvc);

        mvc.perform(claim(buyer, code)).andExpect(status().isCreated());

        assertThat(walletCodes(buyer)).contains(code);
    }

    @Test
    @DisplayName("A blank code is 400 VALIDATION_FAILED, and a Claim needs a signed-in Buyer")
    void validatesAndNeedsAuth() throws Exception {
        Tokens buyer = AuthSupport.registerMobile(mvc);
        mvc.perform(claim(buyer, " ")).andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                VoucherSupport.WALLET + "/claims")
                        .contentType("application/json")
                        .content("{\"code\":\"X\"}"))
                .andExpect(status().isUnauthorized());
    }
}
