package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createOption;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.valueIds;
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

/** Concurrent Variant creates against the cap and against one combination (ticket 03, stories 15, 16, 19). */
@IntegrationTest
@AutoConfigureMockMvc
class VariantLimitRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    VariantLimitRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private String outcome(Tokens seller, UUID product, String body) throws Exception {
        var response =
                mvc.perform(variantRequest(seller, product, body)).andReturn().getResponse();
        return response.getStatus() == 201
                ? "201"
                : response.getStatus() + " "
                        + response.getContentAsString().replaceAll(".*\"code\":\"(\\w+)\".*", "$1");
    }

    @Test
    @DisplayName("With 99 Variants, concurrent creates give exactly one 201 and the rest 422 CATALOG_LIMIT_EXCEEDED")
    void capHoldsUnderConcurrency() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        String[] many = new String[20];
        for (int i = 0; i < many.length; i++) {
            many[i] = "v" + i;
        }
        List<UUID> first = valueIds(createOption(mvc, seller, product, "One", many));
        List<UUID> second = valueIds(createOption(mvc, seller, product, "Two", "a", "b", "c", "d", "e", "f"));
        List<String> bodies = new ArrayList<>();
        for (UUID a : first) {
            for (UUID b : second) {
                bodies.add(variantBody(List.of(a, b), "S" + bodies.size(), "1000", null, null));
            }
        }
        for (int i = 0; i < 99; i++) {
            assertThat(outcome(seller, product, bodies.get(i))).isEqualTo("201");
        }

        // when
        List<Callable<String>> attempts = new ArrayList<>();
        for (int i = 99; i < 104; i++) {
            String body = bodies.get(i);
            attempts.add(() -> outcome(seller, product, body));
        }
        List<String> results = RaceSupport.raceAll(attempts);

        // then
        assertThat(results.stream().filter("201"::equals)).hasSize(1);
        assertThat(results.stream().filter("422 CATALOG_LIMIT_EXCEEDED"::equals))
                .hasSize(4);
        assertThat(jdbc.queryForObject("select count(*) from variants", Integer.class))
                .isEqualTo(100);
    }

    @Test
    @DisplayName("Concurrent creates of one combination give one 201 and the rest 409 CATALOG_COMBINATION_TAKEN")
    void oneWinnerPerCombination() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        List<UUID> colour = valueIds(createOption(mvc, seller, product, "Colour", "Red"));
        List<Callable<String>> attempts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String body = variantBody(List.of(colour.get(0)), "SKU-" + i, "1000", null, null);
            attempts.add(() -> outcome(seller, product, body));
        }

        // when
        List<String> results = RaceSupport.raceAll(attempts);

        // then
        assertThat(results.stream().filter("201"::equals)).hasSize(1);
        assertThat(results.stream().filter("409 CATALOG_COMBINATION_TAKEN"::equals))
                .hasSize(4);
    }
}
