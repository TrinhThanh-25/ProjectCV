package com.trinhthanh.marketplace.promotion.internal.web.admin;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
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
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Platform voucher management (vouchers ticket 01, stories 1-7 and 9; NFR 1, 5). */
@IntegrationTest
@AutoConfigureMockMvc
class AdminVoucherIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final TestClock clock;
    private final ConfirmedImages images;

    AdminVoucherIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private String create(Tokens admin, String kind, String code, Instant from, Instant until) throws Exception {
        return mvc.perform(VoucherSupport.create(admin, body(kind, code, from, until)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("Story 1: a global voucher is created, its code uppercased, usedCount 0")
    void createsGlobalVoucher() throws Exception {
        Instant now = clock.instant();
        String code = newCode();
        mvc.perform(VoucherSupport.create(
                        admin(), body("GLOBAL", code.toLowerCase(Locale.ROOT), now, now.plus(Duration.ofDays(7)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("GLOBAL"))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.usedCount").value(0))
                .andExpect(jsonPath("$.value").value(10))
                .andExpect(jsonPath("$.minSpend.amount").value("100000"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Story 2: a code-only voucher is created")
    void createsCodeOnlyVoucher() throws Exception {
        Instant now = clock.instant();
        mvc.perform(VoucherSupport.create(admin(), body("CODE_ONLY", newCode(), now, now.plus(Duration.ofDays(7)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("CODE_ONLY"));
    }

    static Stream<Arguments> badTerms() {
        return Stream.of(
                Arguments.of("percentage 0", "\"discountType\":\"PERCENTAGE\",\"value\":0", "value"),
                Arguments.of("percentage 101", "\"discountType\":\"PERCENTAGE\",\"value\":101", "valueValid"),
                Arguments.of("amount 0", "\"discountType\":\"FIXED_AMOUNT\",\"value\":0", "value"),
                Arguments.of(
                        "negative min spend", "\"minSpend\":{\"amount\":\"-1\",\"currency\":\"VND\"}", "minSpendValid"),
                Arguments.of(
                        "zero max discount",
                        "\"maxDiscount\":{\"amount\":\"0\",\"currency\":\"VND\"}",
                        "maxDiscountValid"),
                Arguments.of("usage limit 0", "\"usageLimit\":0", "usageLimit"),
                Arguments.of("blank title", "\"title\":\" \"", "title"),
                Arguments.of("short code", "\"code\":\"AB1\"", "code"),
                Arguments.of("symbol in code", "\"code\":\"AB-12345\"", "code"),
                Arguments.of("until before from", "\"validUntil\":\"2000-01-01T00:00:00Z\"", "windowValid"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("badTerms")
    @DisplayName("Story 3, NFR 5: every invalid term is 400 VALIDATION_FAILED naming the field")
    void invalidTermsAre400(String label, String override, String field) throws Exception {
        Instant now = clock.instant();
        // a later key wins in Jackson, so the override replaces the valid term
        String valid = body("GLOBAL", newCode(), now, now.plus(Duration.ofDays(7)));
        String json = valid.substring(0, valid.length() - 1) + "," + override + "}";
        String response = mvc.perform(VoucherSupport.create(admin(), json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<String> fields = JsonPath.read(response, "$.errors[*].field");
        assertThat(fields).contains(field);
    }

    @Test
    @DisplayName("Story 4: a code taken in another letter case is 409 PROMOTION_CODE_TAKEN")
    void duplicateCodeIs409() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        String code = newCode();
        create(admin, "GLOBAL", code, now, now.plus(Duration.ofDays(7)));

        mvc.perform(VoucherSupport.create(
                        admin, body("CODE_ONLY", code.toLowerCase(Locale.ROOT), now, now.plus(Duration.ofDays(7)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROMOTION_CODE_TAKEN"));
    }

    @Test
    @DisplayName("Story 5: the list is newest first, with usedCount and a status derived from the clock")
    void listsNewestFirstWithStatus() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        Duration day = Duration.ofDays(1);
        UUID upcoming = id(create(admin, "GLOBAL", newCode(), now.plus(day), now.plus(day.multipliedBy(2))));
        UUID active = id(create(admin, "GLOBAL", newCode(), now.minus(day), now.plus(day)));
        UUID expiring = id(create(admin, "GLOBAL", newCode(), now.minus(day), now.plus(Duration.ofMinutes(1))));
        UUID deactivated = id(create(admin, "CODE_ONLY", newCode(), now.minus(day), now.plus(day)));
        mvc.perform(VoucherSupport.deactivate(admin, deactivated)).andExpect(status().isNoContent());
        clock.advance(Duration.ofMinutes(2));
        ;

        String list = mvc.perform(VoucherSupport.read(admin, "?page=0&size=4"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        List<String> ids = JsonPath.read(list, "$.content[*].id");
        List<String> statuses = JsonPath.read(list, "$.content[*].status");
        List<Integer> used = JsonPath.read(list, "$.content[*].usedCount");
        assertThat(ids)
                .containsExactly(deactivated.toString(), expiring.toString(), active.toString(), upcoming.toString());
        assertThat(statuses).containsExactly("DEACTIVATED", "EXPIRED", "ACTIVE", "UPCOMING");
        assertThat(used).containsOnly(0);
    }

    @Test
    @DisplayName("Story 6: the detail has every term, and an unknown id is 404")
    void detail() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        UUID id = id(create(admin, "GLOBAL", newCode(), now, now.plus(Duration.ofDays(7))));

        mvc.perform(VoucherSupport.read(admin, "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.maxDiscount.amount").value("50000"))
                .andExpect(jsonPath("$.usageLimit").value(100))
                .andExpect(jsonPath("$.validUntil").exists());
    }

    @Test
    @DisplayName("Story 6: an unknown id is 404 PROMOTION_VOUCHER_NOT_FOUND")
    void unknownIdIs404() throws Exception {
        mvc.perform(VoucherSupport.read(admin(), "/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_NOT_FOUND"));
    }

    @Test
    @DisplayName("Story 7: every term of an unused voucher can be edited")
    void editsUnusedVoucher() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        UUID id = id(create(admin, "GLOBAL", newCode(), now, now.plus(Duration.ofDays(7))));

        mvc.perform(VoucherSupport.edit(
                        admin, id, VoucherSupport.editBody("New title", 20, now, now.plus(Duration.ofDays(9)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.value").value(20))
                .andExpect(jsonPath("$.minSpend.amount").value("200000"))
                .andExpect(jsonPath("$.maxDiscount").doesNotExist());
        mvc.perform(VoucherSupport.read(admin, "/" + id))
                .andExpect(jsonPath("$.title").value("New title"));
    }

    @Test
    @DisplayName("Story 7: the same edit sent twice answers the same 200, with no key")
    void repeatedEditIsSame() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        UUID id = id(create(admin, "GLOBAL", newCode(), now, now.plus(Duration.ofDays(7))));
        String edit = VoucherSupport.editBody("Same", 15, now, now.plus(Duration.ofDays(8)));

        String first = mvc.perform(VoucherSupport.edit(admin, id, edit))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String second = mvc.perform(VoucherSupport.edit(admin, id, edit))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(second).isEqualTo(first);
    }

    @Test
    @DisplayName("Story 9: deactivating twice answers 204 both times, and a deactivated voucher cannot be edited")
    void deactivateIsRepeatable() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        UUID id = id(create(admin, "GLOBAL", newCode(), now, now.plus(Duration.ofDays(7))));

        mvc.perform(VoucherSupport.deactivate(admin, id)).andExpect(status().isNoContent());
        mvc.perform(VoucherSupport.deactivate(admin, id)).andExpect(status().isNoContent());

        mvc.perform(VoucherSupport.read(admin, "/" + id))
                .andExpect(jsonPath("$.status").value("DEACTIVATED"));
        mvc.perform(VoucherSupport.deactivate(admin, UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Story 9: editing a deactivated voucher is 409 PROMOTION_VOUCHER_DEACTIVATED")
    void editDeactivatedIs409() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        UUID id = id(create(admin, "GLOBAL", newCode(), now, now.plus(Duration.ofDays(7))));
        mvc.perform(VoucherSupport.deactivate(admin, id)).andExpect(status().isNoContent());

        mvc.perform(VoucherSupport.edit(
                        admin, id, VoucherSupport.editBody("Late", 5, now, now.plus(Duration.ofDays(7)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROMOTION_VOUCHER_DEACTIVATED"));
    }

    @Test
    @DisplayName("NFR 1: a Buyer is 403 on every endpoint")
    void nonAdminIs403() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        Instant now = clock.instant();
        UUID id = UUID.randomUUID();

        mvc.perform(VoucherSupport.create(buyer, body("GLOBAL", newCode(), now, now.plus(Duration.ofDays(1)))))
                .andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.read(buyer, "")).andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.read(buyer, "/" + id)).andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.edit(buyer, id, VoucherSupport.editBody("x", 1, now, now.plus(Duration.ofDays(1)))))
                .andExpect(status().isForbidden());
        mvc.perform(VoucherSupport.deactivate(buyer, id)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("NFR 5: size above 100 is 400 VALIDATION_FAILED")
    void pageSizeIsCapped() throws Exception {
        mvc.perform(VoucherSupport.read(admin(), "?size=101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private static UUID id(String json) {
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }

    /** An edit of {@link VoucherSupport#body}'s terms: the money terms as created, the rest as given. */
    private static String sameMoneyTerms(String title, int usageLimit, Instant from, Instant until) {
        return """
                {"title":"%s","discountType":"PERCENTAGE","value":10,
                 "minSpend":{"amount":"100000","currency":"VND"},"maxDiscount":{"amount":"50000","currency":"VND"},
                 "usageLimit":%d,"validFrom":"%s","validUntil":"%s"}""".formatted(title, usageLimit, from, until);
    }

    private UUID usedGlobal(Tokens admin, Instant from, Instant until, int uses) throws Exception {
        UUID id = id(create(admin, "GLOBAL", newCode(), from, until));
        for (int i = 0; i < uses; i++) {
            RedemptionSupport.usePlatformVoucher(mvc, db, CartSupport.listed(mvc, db, images), id);
        }
        return id;
    }

    @Test
    @DisplayName("Story 8: after a Redemption, changing the type, value, minimum, maximum or an earlier end is 409")
    void usedVoucherTermsAreLocked() throws Exception {
        Tokens admin = admin();
        Instant from = clock.instant();
        Instant until = from.plus(Duration.ofDays(7));
        UUID id = usedGlobal(admin, from, until, 1);

        for (String edit : List.of(
                VoucherSupport.editBody("T", 20, from, until),
                sameMoneyTerms("T", 100, from, until).replace("\"value\":10", "\"value\":11"),
                sameMoneyTerms("T", 100, from, until).replace("\"amount\":\"100000\"", "\"amount\":\"90000\""),
                sameMoneyTerms("T", 100, from, until).replace("PERCENTAGE", "FIXED_AMOUNT"),
                sameMoneyTerms("T", 100, from, until.minusSeconds(1)))) {
            mvc.perform(VoucherSupport.edit(admin, id, edit))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("PROMOTION_TERMS_LOCKED"));
        }
        mvc.perform(VoucherSupport.read(admin, "/" + id))
                .andExpect(jsonPath("$.value").value(10))
                .andExpect(jsonPath("$.usedCount").value(1));
    }

    @Test
    @DisplayName("Story 8: the same money terms with a new title, a later end and a higher limit are 200")
    void unchangedLockedTermsAreAccepted() throws Exception {
        Tokens admin = admin();
        Instant from = clock.instant();
        Instant until = from.plus(Duration.ofDays(7));
        UUID id = usedGlobal(admin, from, until, 1);

        mvc.perform(VoucherSupport.edit(
                        admin, id, sameMoneyTerms("Renamed", 500, from, until.plus(Duration.ofDays(1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed"))
                .andExpect(jsonPath("$.usageLimit").value(500))
                .andExpect(jsonPath("$.usedCount").value(1));
    }

    @Test
    @DisplayName("Story 8: a usage limit below the count used is 422")
    void usageLimitBelowUsedIs422() throws Exception {
        Tokens admin = admin();
        Instant from = clock.instant();
        Instant until = from.plus(Duration.ofDays(7));
        UUID id = usedGlobal(admin, from, until, 2);

        mvc.perform(VoucherSupport.edit(admin, id, sameMoneyTerms("T", 1, from, until)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PROMOTION_USAGE_LIMIT_BELOW_USED"));
        mvc.perform(VoucherSupport.edit(admin, id, sameMoneyTerms("T", 2, from, until)))
                .andExpect(status().isOk());
    }
}
