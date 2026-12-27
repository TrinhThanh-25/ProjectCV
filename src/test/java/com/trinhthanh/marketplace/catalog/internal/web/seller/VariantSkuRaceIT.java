package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Concurrent creates of one SKU on different Products of one Shop (catalog-and-stock, ticket 03, story 17). */
@IntegrationTest
@AutoConfigureMockMvc
class VariantSkuRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    VariantSkuRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("Concurrent creates of one SKU, in any case, give one 201 and the rest 409 CATALOG_SKU_TAKEN")
    void oneWinnerPerSku() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        List<Callable<String>> attempts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            UUID product = SellerSupport.createProduct(mvc, seller, "Product " + i);
            String sku = i % 2 == 0 ? "SAME-SKU" : "same-sku";
            attempts.add(() -> {
                var response = mvc.perform(
                                variantRequest(seller, product, variantBody(List.of(), sku, "1000", null, 1)))
                        .andReturn()
                        .getResponse();
                return response.getStatus() == 201
                        ? "201"
                        : response.getStatus() + " "
                                + response.getContentAsString().replaceAll(".*\"code\":\"(\\w+)\".*", "$1");
            });
        }

        // when
        List<String> results = RaceSupport.raceAll(attempts);

        // then
        assertThat(results.stream().filter("201"::equals)).hasSize(1);
        assertThat(results.stream().filter("409 CATALOG_SKU_TAKEN"::equals)).hasSize(4);
        assertThat(jdbc.queryForObject("select count(*) from variants", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from stocks", Integer.class))
                .isEqualTo(1);
    }
}
