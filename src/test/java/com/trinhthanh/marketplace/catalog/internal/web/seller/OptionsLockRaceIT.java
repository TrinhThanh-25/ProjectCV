package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createOption;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.keep;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.optionRequest;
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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** An Option create racing a Variant create on a Product with neither (ticket 03, story 18). */
@IntegrationTest
@AutoConfigureMockMvc
class OptionsLockRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    OptionsLockRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName(
            "Never both an Option and a Variant: one 201, and the loser is 409 CATALOG_OPTIONS_LOCKED or 422 CATALOG_COMBINATION_INVALID")
    void neverAVariantMissingAValue() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());

        for (int round = 0; round < 5; round++) {
            UUID product = SellerSupport.createProduct(mvc, seller, "Áo " + round);
            String sku = "SKU-" + round;
            Callable<String> option =
                    () -> code(mvc.perform(optionRequest(seller, product, optionBody("Colour", "Red"))));
            Callable<String> variant = () ->
                    code(mvc.perform(variantRequest(seller, product, variantBody(List.of(), sku, "1000", null, null))));

            // when
            List<String> results = RaceSupport.raceAll(List.of(option, variant));

            // then
            assertThat(results.stream().filter("201"::equals)).hasSize(1);
            assertThat(results.get(0).equals("201") ? results.get(1) : results.get(0))
                    .isIn("409 CATALOG_OPTIONS_LOCKED", "422 CATALOG_COMBINATION_INVALID");
            assertThat(jdbc.queryForObject("""
                            select (select count(*) from product_options where product_id = ?)
                                 + (select count(*) from variants where product_id = ?)""", Integer.class, product, product))
                    .isEqualTo(1);
        }
    }

    @Test
    @DisplayName("Removing a value races a Variant create that uses it: never a Variant on a removed value")
    void removeValueRacesVariantCreate() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());

        for (int round = 0; round < 5; round++) {
            UUID product = SellerSupport.createProduct(mvc, seller, "Áo " + round);
            String option = createOption(mvc, seller, product, "Colour", "Red", "Blue");
            UUID optionId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(option, "$.id"));
            List<UUID> ids = valueIds(option);
            String sku = "SKU-R" + round;
            Callable<String> remove = () -> code(mvc.perform(
                    optionPut(seller, product, optionId, optionPutBody("Colour", keep(ids.get(1), "Blue")))));
            Callable<String> variant = () -> code(mvc.perform(
                    variantRequest(seller, product, variantBody(List.of(ids.get(0)), sku, "1000", null, null))));

            // when
            List<String> results = RaceSupport.raceAll(List.of(remove, variant));

            // then: either the Variant came first (remove is 409) or the removal did (Variant is 422)
            assertThat(results.get(0)).isIn("200", "409 CATALOG_OPTION_VALUE_IN_USE");
            assertThat(results.get(1)).isIn("201", "422 CATALOG_COMBINATION_INVALID");
            assertThat(jdbc.queryForObject("""
                            select count(*) from variant_option_values vov
                            left join product_option_values pov on pov.id = vov.option_value_id
                            where pov.id is null""", Integer.class)).isZero();
            assertThat(results.get(0).equals("200") ^ results.get(1).equals("201"))
                    .isTrue();
        }
    }

    private static String code(org.springframework.test.web.servlet.ResultActions actions) throws Exception {
        var response = actions.andReturn().getResponse();
        return response.getStatus() == 201 || response.getStatus() == 200
                ? String.valueOf(response.getStatus())
                : response.getStatus() + " "
                        + response.getContentAsString().replaceAll(".*\"code\":\"(\\w+)\".*", "$1");
    }
}
