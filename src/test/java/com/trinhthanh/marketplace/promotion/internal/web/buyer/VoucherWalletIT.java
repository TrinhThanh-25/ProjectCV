package com.trinhthanh.marketplace.promotion.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.claim;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.wallet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The Voucher wallet (vouchers ticket 04, story 16; NFR 10). The Redemption filter is tested in ticket 06. */
@IntegrationTest
@AutoConfigureMockMvc
class VoucherWalletIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final IdentityDb db;
    private final TestClock clock;

    VoucherWalletIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    private String create(Tokens admin, String kind, Instant from, Instant until) throws Exception {
        String code = newCode();
        mvc.perform(VoucherSupport.create(admin, body(kind, code, from, until))).andExpect(status().isCreated());
        return code;
    }

    private List<String> codes(Tokens buyer) throws Exception {
        return JsonPath.read(
                mvc.perform(wallet(buyer)).andReturn().getResponse().getContentAsString(), "$[*].code");
    }

    @Test
    @DisplayName("Story 16: global plus claimed, soonest-ending first; deactivated, expired and others' Claims absent")
    void globalPlusClaimed() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        String later = create(admin, "GLOBAL", now.minus(DAY), now.plus(Duration.ofDays(20)));
        String claimed = create(admin, "CODE_ONLY", now.minus(DAY), now.plus(Duration.ofDays(10)));
        String upcoming = create(admin, "GLOBAL", now.plus(DAY), now.plus(Duration.ofDays(30)));
        String unclaimed = create(admin, "CODE_ONLY", now.minus(DAY), now.plus(Duration.ofDays(10)));
        String expiring = create(admin, "GLOBAL", now.minus(DAY), now.plus(Duration.ofMinutes(1)));
        String gone = newCode();
        String json = mvc.perform(VoucherSupport.create(admin, body("GLOBAL", gone, now.minus(DAY), now.plus(DAY))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        mvc.perform(VoucherSupport.deactivate(admin, UUID.fromString(JsonPath.read(json, "$.id"))))
                .andExpect(status().isNoContent());
        Tokens buyer = AuthSupport.registerMobile(mvc);
        Tokens other = AuthSupport.registerMobile(mvc);
        mvc.perform(claim(buyer, claimed)).andExpect(status().isCreated());
        mvc.perform(claim(other, unclaimed)).andExpect(status().isCreated());
        clock.advance(Duration.ofMinutes(2));

        List<String> wallet = codes(buyer);

        assertThat(wallet).contains(later, claimed, upcoming).doesNotContain(unclaimed, expiring, gone);
        assertThat(wallet.indexOf(claimed)).isLessThan(wallet.indexOf(later));
        assertThat(wallet.indexOf(later)).isLessThan(wallet.indexOf(upcoming));
    }

    @Test
    @DisplayName("NFR 10: the wallet takes the same number of queries for 1 and for 6 more vouchers")
    void fixedQueryCount() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Tokens buyer = AuthSupport.registerMobile(mvc);
        Instant now = clock.instant();
        create(admin, "GLOBAL", now.minus(DAY), now.plus(DAY));
        int few = QueryCounter.count(() -> mvc.perform(wallet(buyer)).andExpect(status().isOk()));
        for (int i = 0; i < 3; i++) {
            create(admin, "GLOBAL", now.minus(DAY), now.plus(DAY));
            String code = create(admin, "CODE_ONLY", now.minus(DAY), now.plus(DAY));
            mvc.perform(claim(buyer, code)).andExpect(status().isCreated());
        }

        int many = QueryCounter.count(() -> mvc.perform(wallet(buyer)).andExpect(status().isOk()));

        assertThat(many).isEqualTo(few);
    }

    @Test
    @DisplayName("Story 16: a voucher the Buyer has redeemed leaves their wallet")
    void redeemedVoucherLeavesWallet() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        Instant now = clock.instant();
        String code = create(admin, "GLOBAL", now.minus(DAY), now.plus(DAY));
        List<String> ids = JsonPath.read(
                mvc.perform(VoucherSupport.read(admin, "?size=100"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.content[?(@.code=='" + code + "')].id");
        UUID id = UUID.fromString(ids.get(0));
        RedemptionSupport.Shopper shopper =
                RedemptionSupport.shopper(mvc, db, CartSupport.listed(mvc, db, new ConfirmedImages(mvc)), 2);
        assertThat(codes(shopper.buyer())).contains(code);
        RedemptionSupport.applyPlatformVoucher(mvc, shopper, id);

        OrderSupport.checkoutOk(mvc, shopper.buyer(), shopper.address());

        assertThat(codes(shopper.buyer())).doesNotContain(code);
    }
}
