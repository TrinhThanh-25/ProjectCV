package com.trinhthanh.marketplace.shop.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogFixtures.action;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures;
import com.trinhthanh.marketplace.testsupport.CatalogFixtures.Setup;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit P1, SHP-30/40/41/42/46 and PUB-41: Shop profile writes are last write wins, status writes are
 * independent of the profile, and a publish racing a reactivation never leaves an ACTIVE Product in an INACTIVE Shop.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ShopRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ShopRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private static MockHttpServletRequestBuilder replace(Tokens t, String name, String description) {
        return put("/api/v1/seller/shop")
                .header(HttpHeaders.AUTHORIZATION, t.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","description":"%s","addressLine":"%s"}""".formatted(name, description, SellerSupport.ADDRESS));
    }

    private static MockHttpServletRequestBuilder shopAction(Tokens t, String action) {
        return post("/api/v1/seller/shop/" + action).header(HttpHeaders.AUTHORIZATION, t.bearer());
    }

    /** The status, with the error code when it is a refusal, so a failure names what the server said. */
    private Callable<String> call(MockHttpServletRequestBuilder request) {
        return () -> {
            var response = mvc.perform(request).andReturn().getResponse();
            return response.getStatus() < 400
                    ? String.valueOf(response.getStatus())
                    : response.getStatus() + " " + JsonPath.read(response.getContentAsString(), "$.code");
        };
    }

    private Map<String, @Nullable Object> shop() {
        return jdbc.queryForMap("select name, description, status from shops");
    }

    @Test
    @DisplayName("SHP-30/40: concurrent profile replacements both answer 200 and leave one request's fields whole")
    void concurrentReplacementsAreLastWriteWins() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        assertThat(RaceSupport.raceAll(List.of(
                        call(replace(seller, "Name One", "Desc One")), call(replace(seller, "Name Two", "Desc Two")))))
                .containsExactly("200", "200");
        Map<String, @Nullable Object> shop = shop();
        assertThat(shop.get("name") + "|" + shop.get("description")).isIn("Name One|Desc One", "Name Two|Desc Two");
    }

    @Test
    @DisplayName("SHP-41: a profile update racing a deactivation keeps both effects")
    void updateRacingDeactivation() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        assertThat(RaceSupport.raceAll(
                        List.of(call(replace(seller, "Renamed", "Fresh")), call(shopAction(seller, "deactivate")))))
                .containsExactly("200", "200");
        assertThat(shop()).containsEntry("name", "Renamed").containsEntry("status", "INACTIVE");
    }

    @Test
    @DisplayName("SHP-42: a deactivation racing a reactivation ends ACTIVE or INACTIVE, both answered 200")
    void deactivationRacingReactivation() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        assertThat(mvc.perform(shopAction(seller, "deactivate"))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(200);
        assertThat(RaceSupport.raceAll(
                        List.of(call(shopAction(seller, "reactivate")), call(shopAction(seller, "deactivate")))))
                .containsExactly("200", "200");
        assertThat(Objects.requireNonNull(shop().get("status"))).isIn("ACTIVE", "INACTIVE");
    }

    @Test
    @DisplayName("SHP-46/PUB-41: a publish racing a reactivation never leaves an ACTIVE Product in an INACTIVE Shop")
    void publishRacingReactivation() throws Exception {
        Setup s = CatalogFixtures.hiddenProduct(mvc, db, images);
        assertThat(mvc.perform(shopAction(s.seller(), "deactivate"))
                        .andReturn()
                        .getResponse()
                        .getStatus())
                .isEqualTo(200);
        List<String> statuses =
                RaceSupport.raceAll(List.of(call(action(s, "publish")), call(shopAction(s.seller(), "reactivate"))));
        assertThat(statuses.get(0)).isIn("200", "409 CATALOG_PRODUCT_NOT_PUBLISHABLE");
        assertThat(statuses.get(1)).isEqualTo("200");
        String product = jdbc.queryForObject("select status from products where id = ?", String.class, s.product());
        if ("ACTIVE".equals(product)) {
            assertThat(shop()).containsEntry("status", "ACTIVE");
        }
        assertThat("200".equals(statuses.get(0)))
                .as("publish 200 exactly when the Product is ACTIVE")
                .isEqualTo("ACTIVE".equals(product));
    }
}
