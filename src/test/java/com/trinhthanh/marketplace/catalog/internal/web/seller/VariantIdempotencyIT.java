package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures.Setup;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Variant and Stock endpoints: one replay test per endpoint. */
@IntegrationTest
@AutoConfigureMockMvc
class VariantIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    VariantIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private int count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args));
    }

    private int stock(UUID variant) {
        return count("select available + reserved from stocks where variant_id = ?", variant);
    }

    @Test
    @DisplayName(
            "VAR-63: a same-key Variant creation sent twice returns the same Variant, one Variant and one Stock row")
    void sameKeyCreate() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        Tokens seller = s.seller();
        UUID product = SellerSupport.createProduct(mvc, seller, "Bare");
        MockHttpServletRequestBuilder request = keyed(
                CatalogSupport.variantRequest(
                        seller, product, CatalogSupport.variantBody(List.of(), "SKU-K", "100", null, 4)),
                "var63");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
        assertThat(count("select count(*) from variants where product_id = ?", product))
                .isEqualTo(1);
        assertThat(count(
                        "select count(*) from stocks s join variants v on v.id = s.variant_id where v.product_id = ?",
                        product))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("VAR-64: a same-key Variant update sent twice answers the same body")
    void sameKeyUpdate() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletRequestBuilder request = keyed(
                CatalogSupport.variantPut(
                        s.seller(), s.product(), s.variant(), CatalogSupport.variantPutBody("SKU-U", "200", null, 6)),
                "var64");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
    }

    @Test
    @DisplayName("VAR-65: a same-key Variant deletion sent twice answers 204 both times")
    void sameKeyDelete() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletRequestBuilder request =
                keyed(CatalogSupport.variantDelete(s.seller(), s.product(), s.variant()), "var65");
        assertThat(response(mvc, request).getStatus()).isEqualTo(204);
        assertThat(response(mvc, request).getStatus()).isEqualTo(204);
        assertThat(count("select count(*) from variants where id = ?", s.variant()))
                .isZero();
    }

    @Test
    @DisplayName("STK-26: a same-key Stock update sent twice answers the same body")
    void sameKeyStockUpdate() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        MockHttpServletRequestBuilder request = keyed(
                CatalogSupport.variantPut(
                        s.seller(), s.product(), s.variant(), CatalogSupport.variantPutBody("SKU-S", "100", null, 5)),
                "stk26");
        MockHttpServletResponse first = response(mvc, request);
        assertThat(seen(response(mvc, request))).isEqualTo(seen(first));
        assertThat(stock(s.variant())).isEqualTo(5);
    }
}
