package com.trinhthanh.marketplace.promotion.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.RedemptionSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Shop voucher management (vouchers ticket 02, stories 10-12; NFR 1, 2). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerVoucherIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final TestClock clock;
    private final ConfirmedImages images;

    SellerVoucherIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private String body(String code) {
        Instant now = clock.instant();
        return shopBody(code, now, now.plus(Duration.ofDays(7)));
    }

    @Test
    @DisplayName("Story 10: a Shop voucher is created, its code uppercased, usedCount 0, no platform kind")
    void createsShopVoucher() throws Exception {
        String code = newCode();
        mvc.perform(VoucherSupport.shopCreate(seller(), body(code.toLowerCase(java.util.Locale.ROOT))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.usedCount").value(0))
                .andExpect(jsonPath("$.kind").doesNotExist())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Story 10: the same code in another Shop is allowed")
    void sameCodeInAnotherShopIsAllowed() throws Exception {
        String code = newCode();
        mvc.perform(VoucherSupport.shopCreate(seller(), body(code))).andExpect(status().isCreated());
        mvc.perform(VoucherSupport.shopCreate(seller(), body(code))).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Story 10: the same code twice in one Shop is 409 PROMOTION_CODE_TAKEN")
    void duplicateCodeInShopIs409() throws Exception {
        Tokens seller = seller();
        String code = newCode();
        mvc.perform(VoucherSupport.shopCreate(seller, body(code))).andExpect(status().isCreated());
        mvc.perform(VoucherSupport.shopCreate(seller, body(code)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROMOTION_CODE_TAKEN"));
    }

    @Test
    @DisplayName("Story 11: the list holds only the Shop's own vouchers, newest first")
    void listsOwnNewestFirst() throws Exception {
        Tokens seller = seller();
        UUID first = VoucherSupport.createShopVoucher(mvc, seller, clock.instant());
        UUID second = VoucherSupport.createShopVoucher(mvc, seller, clock.instant());
        VoucherSupport.createShopVoucher(mvc, seller(), clock.instant());

        String list = mvc.perform(VoucherSupport.shopRead(seller, "?page=0&size=10"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        List<String> ids = JsonPath.read(list, "$.content[*].id");
        assertThat(ids).containsExactly(second.toString(), first.toString());
    }

    @Test
    @DisplayName("Story 11: a Shop voucher is edited, then deactivated, and then cannot be edited")
    void editsAndDeactivates() throws Exception {
        Tokens seller = seller();
        Instant now = clock.instant();
        UUID id = VoucherSupport.createShopVoucher(mvc, seller, now);

        mvc.perform(VoucherSupport.shopEdit(
                        seller, id, VoucherSupport.editBody("Spring", 15, now, now.plus(Duration.ofDays(7)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Spring"))
                .andExpect(jsonPath("$.value").value(15));
        mvc.perform(VoucherSupport.shopDeactivate(seller, id)).andExpect(status().isNoContent());
        mvc.perform(VoucherSupport.shopDeactivate(seller, id)).andExpect(status().isNoContent());
        mvc.perform(VoucherSupport.shopRead(seller, "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEACTIVATED"));
        mvc.perform(VoucherSupport.shopEdit(
                        seller, id, VoucherSupport.editBody("Late", 5, now, now.plus(Duration.ofDays(7)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_DEACTIVATED"));
    }

    @Test
    @DisplayName("Story 12: another Shop's voucher, and a Platform voucher, answer the unknown id's 404 body")
    void otherShopsVoucherIs404() throws Exception {
        Tokens owner = seller();
        Tokens other = seller();
        Instant now = clock.instant();
        UUID theirs = VoucherSupport.createShopVoucher(mvc, owner, now);
        UUID platform =
                VoucherSupport.createGlobal(mvc, AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail()), now);
        String edit = VoucherSupport.editBody("Mine now", 5, now, now.plus(Duration.ofDays(7)));

        UUID missing = UUID.randomUUID();
        String unknown = mvc.perform(VoucherSupport.shopRead(other, "/" + missing))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString()
                .replaceAll("\"instance\":\"[^\"]*\",", "");

        for (UUID id : List.of(theirs, platform)) {
            assertThat(text(
                            mvc.perform(VoucherSupport.shopRead(other, "/" + id))
                                    .andReturn()
                                    .getResponse(),
                            id))
                    .isEqualTo(unknown);
            assertThat(text(
                            mvc.perform(VoucherSupport.shopEdit(other, id, edit))
                                    .andReturn()
                                    .getResponse(),
                            id))
                    .isEqualTo(unknown);
            assertThat(text(
                            mvc.perform(VoucherSupport.shopDeactivate(other, id))
                                    .andReturn()
                                    .getResponse(),
                            id))
                    .isEqualTo(unknown);
        }
        // The owner's voucher is untouched.
        mvc.perform(VoucherSupport.shopRead(owner, "/" + theirs))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.title").value("Welcome"));
    }

    @Test
    @DisplayName("NFR 1: a Buyer is 403 on every endpoint")
    void nonSellerIs403() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID id = UUID.randomUUID();
        Instant now = clock.instant();

        mvc.perform(VoucherSupport.shopCreate(buyer, body(newCode()))).andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.shopRead(buyer, "")).andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.shopRead(buyer, "/" + id)).andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.shopEdit(buyer, id, VoucherSupport.editBody("x", 1, now, now.plusSeconds(60))))
                .andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.shopDeactivate(buyer, id)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("NFR 1: a Seller with no Shop is 404 SHOP_NOT_FOUND")
    void sellerWithoutShopIsNotFound() throws Exception {
        Tokens seller = SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());

        mvc.perform(VoucherSupport.shopCreate(seller, body(newCode())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        mvc.perform(VoucherSupport.shopRead(seller, ""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
    }

    /** The body without its {@code instance} path, which names the route, so equal bodies are equal strings. */
    private static String text(MockHttpServletResponse response, UUID id) throws Exception {
        return response.getContentAsString().replace(id.toString(), "ID").replaceAll("\"instance\":\"[^\"]*\",", "");
    }

    @Test
    @DisplayName("Story 11: a used Shop voucher's money terms lock the same way")
    void usedVoucherTermsAreLocked() throws Exception {
        Tokens seller = seller();
        Instant now = clock.instant();
        UUID id = VoucherSupport.createShopVoucher(mvc, seller, now);
        RedemptionSupport.useShopVoucher(mvc, db, CartSupport.listedOf(mvc, seller, images), id);

        mvc.perform(VoucherSupport.shopEdit(
                        seller, id, VoucherSupport.editBody("Spring", 15, now, now.plus(Duration.ofDays(7)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROMOTION_TERMS_LOCKED"));
    }
}
