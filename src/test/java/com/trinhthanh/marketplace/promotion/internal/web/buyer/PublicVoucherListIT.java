package com.trinhthanh.marketplace.promotion.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VoucherSupport.body;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.newCode;
import static com.trinhthanh.marketplace.testsupport.VoucherSupport.shopBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.VoucherSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The public voucher lists (vouchers ticket 03, stories 13-15; NFR 1, 3, 5, 10). */
@IntegrationTest
@AutoConfigureMockMvc
class PublicVoucherListIT {

    private static final Duration DAY = Duration.ofDays(1);

    private final MockMvc mvc;
    private final IdentityDb db;
    private final TestClock clock;

    PublicVoucherListIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.clock = clock;
    }

    private Tokens admin() throws Exception {
        return AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
    }

    private String slugOf(Tokens seller) throws Exception {
        String json = mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.slug");
    }

    /** Creates a voucher; {@code kind} is GLOBAL or CODE_ONLY for the Admin and null for the Seller. Returns its code. */
    private String create(Tokens who, @Nullable String kind, Instant from, Instant until) throws Exception {
        String code = newCode();
        var request = kind == null
                ? VoucherSupport.shopCreate(who, shopBody(code, from, until))
                : VoucherSupport.create(who, body(kind, code, from, until));
        mvc.perform(request).andExpect(status().isCreated());
        return code;
    }

    private String json(String path) throws Exception {
        return mvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static List<String> codes(String json) {
        return JsonPath.read(json, "$.content[*].code");
    }

    /** Every code of a list, page by page. */
    private List<String> walk(String path, int size) throws Exception {
        List<String> all = new ArrayList<>();
        String cursor = null;
        do {
            String page = json(path + (path.contains("?") ? "&" : "?") + "size=" + size
                    + (cursor == null ? "" : "&cursor=" + cursor));
            all.addAll(codes(page));
            cursor = JsonPath.read(page, "$.nextCursor");
        } while (cursor != null);
        return all;
    }

    @Test
    @DisplayName(
            "Story 13: only active global vouchers, soonest-ending first; upcoming, code-only and deactivated absent")
    void listsOnlyActiveGlobal() throws Exception {
        Tokens admin = admin();
        Instant now = clock.instant();
        String later = create(admin, "GLOBAL", now.minus(DAY), now.plus(Duration.ofDays(20)));
        String sooner = create(admin, "GLOBAL", now.minus(DAY), now.plus(Duration.ofDays(10)));
        String upcoming = create(admin, "GLOBAL", now.plus(DAY), now.plus(Duration.ofDays(5)));
        String codeOnly = create(admin, "CODE_ONLY", now.minus(DAY), now.plus(Duration.ofDays(15)));
        String gone = create(admin, "GLOBAL", now.minus(DAY), now.plus(Duration.ofDays(12)));
        UUID goneId = UUID.fromString(String.valueOf(JsonPath.read(
                        mvc.perform(VoucherSupport.read(admin, "?size=100"))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(),
                        "$.content[?(@.code=='" + gone + "')].id")
                .toString()
                .replaceAll("[\\[\\]\"]", "")));
        mvc.perform(VoucherSupport.deactivate(admin, goneId)).andExpect(status().isNoContent());

        List<String> listed = walk("/api/v1/vouchers", 100);

        assertThat(listed).contains(sooner, later).doesNotContain(upcoming, codeOnly, gone);
        assertThat(listed.indexOf(sooner)).isLessThan(listed.indexOf(later));
    }

    @Test
    @DisplayName("Story 14: a Shop's active vouchers, soonest-ending first, and nobody else's")
    void listsShopVouchers() throws Exception {
        Tokens seller = seller();
        Instant now = clock.instant();
        String later = create(seller, null, now.minus(DAY), now.plus(Duration.ofDays(20)));
        String sooner = create(seller, null, now.minus(DAY), now.plus(Duration.ofDays(10)));
        String other = create(seller(), null, now.minus(DAY), now.plus(Duration.ofDays(10)));

        assertThat(codes(json("/api/v1/shops/" + slugOf(seller) + "/vouchers")))
                .containsExactly(sooner, later)
                .doesNotContain(other);
    }

    @Test
    @DisplayName("Story 14: an unknown Slug and an inactive Shop's Slug answer the same 404 SHOP_NOT_FOUND")
    void unknownAndInactiveSlugAnswerAlike() throws Exception {
        Tokens seller = seller();
        String slug = slugOf(seller);
        mvc.perform(post("/api/v1/seller/shop/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());

        String inactive = mvc.perform(get("/api/v1/shops/" + slug + "/vouchers"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(get("/api/v1/shops/no-such-shop-" + UUID.randomUUID() + "/vouchers"))
                .andExpect(status().isNotFound())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(withoutInstance(inactive)).isEqualTo(withoutInstance(unknown));
    }

    private static String withoutInstance(String problem) {
        return problem.replaceAll("\"instance\":\"[^\"]*\"", "");
    }

    @Test
    @DisplayName("Story 15: availability=upcoming lists vouchers that have not begun, in both lists; time moves them")
    void upcomingFilter() throws Exception {
        Tokens admin = admin();
        Tokens seller = seller();
        String slug = slugOf(seller);
        Instant now = clock.instant();
        String globalSoon = create(admin, "GLOBAL", now.plus(DAY), now.plus(Duration.ofDays(5)));
        String shopSoon = create(seller, null, now.plus(DAY), now.plus(Duration.ofDays(5)));
        String shopActive = create(seller, null, now.minus(DAY), now.plus(Duration.ofDays(5)));

        assertThat(walk("/api/v1/vouchers?availability=upcoming", 100)).contains(globalSoon);
        assertThat(codes(json("/api/v1/shops/" + slug + "/vouchers?availability=upcoming")))
                .containsExactly(shopSoon);
        assertThat(codes(json("/api/v1/shops/" + slug + "/vouchers"))).containsExactly(shopActive);

        clock.advance(Duration.ofDays(2));
        assertThat(walk("/api/v1/vouchers", 100)).contains(globalSoon);
        assertThat(codes(json("/api/v1/shops/" + slug + "/vouchers?availability=upcoming")))
                .isEmpty();
        mvc.perform(get("/api/v1/vouchers?availability=sometime")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("NFR 1: anonymous callers read both lists")
    void anonymousCanRead() throws Exception {
        Tokens seller = seller();
        mvc.perform(get("/api/v1/vouchers")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/shops/" + slugOf(seller) + "/vouchers")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("NFR 3: an entry carries the code, terms and window, never usedCount or usageLimit")
    void fieldSetHasNoUsage() throws Exception {
        Tokens seller = seller();
        Instant now = clock.instant();
        create(seller, null, now.minus(DAY), now.plus(DAY));

        String entry = json("/api/v1/shops/" + slugOf(seller) + "/vouchers");

        assertThat(JsonPath.<java.util.Map<String, Object>>read(entry, "$.content[0]")
                        .keySet())
                .containsExactlyInAnyOrder(
                        "id",
                        "code",
                        "title",
                        "discountType",
                        "value",
                        "minSpend",
                        "maxDiscount",
                        "validFrom",
                        "validUntil");
    }

    @Test
    @DisplayName("NFR 5: a size above 100 or below 1 is 400 VALIDATION_FAILED; 100 is fine")
    void pageSizeIsCapped() throws Exception {
        mvc.perform(get("/api/v1/vouchers?size=100")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/vouchers?size=101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/vouchers?size=0")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("NFR 5: following nextCursor visits every voucher once, in order, and the last page has no cursor")
    void cursorWalksAllPages() throws Exception {
        Tokens seller = seller();
        Instant now = clock.instant();
        List<String> created = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            created.add(create(seller, null, now.minus(DAY), now.plus(Duration.ofDays(i))));
        }
        String path = "/api/v1/shops/" + slugOf(seller) + "/vouchers";

        assertThat(JsonPath.<String>read(json(path + "?size=2"), "$.nextCursor"))
                .isNotNull();
        assertThat(walk(path, 2)).containsExactlyElementsOf(created);
        assertThat(JsonPath.<String>read(json(path + "?size=5"), "$.nextCursor"))
                .isNull();
    }

    @Test
    @DisplayName("NFR 5: a cursor that does not decode is 400 VALIDATION_FAILED, in both lists")
    void badCursorIs400() throws Exception {
        Tokens seller = seller();
        for (String path : List.of("/api/v1/vouchers", "/api/v1/shops/" + slugOf(seller) + "/vouchers")) {
            mvc.perform(get(path + "?cursor=not-a-cursor"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    @DisplayName("NFR 10: a list takes the same number of queries whatever it holds")
    void fixedQueryCount() throws Exception {
        Tokens one = seller();
        Tokens many = seller();
        Instant now = clock.instant();
        create(one, null, now.minus(DAY), now.plus(DAY));
        for (int i = 1; i <= 5; i++) {
            create(many, null, now.minus(DAY), now.plus(Duration.ofDays(i)));
        }
        String oneUrl = "/api/v1/shops/" + slugOf(one) + "/vouchers";
        String manyUrl = "/api/v1/shops/" + slugOf(many) + "/vouchers";

        int countOne = QueryCounter.count(() -> mvc.perform(get(oneUrl)).andExpect(status().isOk()));
        int countMany = QueryCounter.count(() -> mvc.perform(get(manyUrl)).andExpect(status().isOk()));

        assertThat(countMany).isEqualTo(countOne);
    }
}
