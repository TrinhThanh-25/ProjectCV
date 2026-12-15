package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantDelete;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Concurrent publishes of one Product (ticket 04, stories 25, 26). */
@IntegrationTest
@AutoConfigureMockMvc
class PublishRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;
    private final ConfirmedImages images;
    private final TestClock clock;

    PublishRaceIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.clock = clock;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Concurrent re-publishes of a hidden Product all answer 200 and keep the first publication time")
    void firstPublicationIsSetOnce() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        String created = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Áo","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, images.confirmedJpeg(seller))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(created, "$.id"));
        createSimpleVariant(mvc, seller, id, "SKU-1", 3);

        mvc.perform(post("/api/v1/seller/products/" + id + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/seller/products/" + id + "/hide").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(status().isOk());
        // a later clock: a racer that stamped again would leave and report this time instead of the first one
        clock.advance(Duration.ofMinutes(1));

        List<String> bodies = RaceSupport.raceAll(
                5,
                () -> mvc.perform(post("/api/v1/seller/products/" + id + "/publish")
                                .header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString());

        assertThat(bodies)
                .extracting(body -> Instant.parse(JsonPath.read(body, "$.firstPublishedAt")))
                .containsOnly(TestInfrastructure.NOW);
        assertThat(jdbc.queryForObject("select first_published_at from products where id = ?", Timestamp.class, id))
                .isEqualTo(Timestamp.from(TestInfrastructure.NOW));
        assertThat(jdbc.queryForObject("select status from products where id = ?", String.class, id))
                .isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName(
            "Deleting the only Variant races a publish: published with a Variant, or the delete won and publish is 409")
    void deleteRacesPublish() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());

        for (int round = 0; round < 5; round++) {
            String created = mvc.perform(post("/api/v1/seller/products")
                            .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Áo","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, images.confirmedJpeg(seller))))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            UUID id = UUID.fromString(JsonPath.read(created, "$.id"));
            UUID variant = createSimpleVariant(mvc, seller, id, "SKU-D" + round, 3);
            Callable<Integer> publish = () -> mvc.perform(post("/api/v1/seller/products/" + id + "/publish")
                            .header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                    .andReturn()
                    .getResponse()
                    .getStatus();
            Callable<Integer> delete = () -> mvc.perform(variantDelete(seller, id, variant))
                    .andReturn()
                    .getResponse()
                    .getStatus();

            List<Integer> results = RaceSupport.raceAll(List.of(publish, delete));

            Integer variants =
                    jdbc.queryForObject("select count(*) from variants where product_id = ?", Integer.class, id);
            String status = jdbc.queryForObject("select status from products where id = ?", String.class, id);
            if (results.get(0) == 200) {
                // publish first: the Variant stays and the delete is refused; or delete first is impossible (409)
                assertThat(results.get(1)).isEqualTo(409);
                assertThat(variants).isEqualTo(1);
                assertThat(status).isEqualTo("ACTIVE");
            } else {
                assertThat(results).containsExactly(409, 204);
                assertThat(variants).isEqualTo(0);
                assertThat(status).isEqualTo("HIDDEN");
            }
        }
    }
}
