package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SeededCategories;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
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

    PublishRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Concurrent publishes all answer 200 and leave one first publication time")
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

        List<Integer> statuses = RaceSupport.raceAll(
                5,
                () -> mvc.perform(post("/api/v1/seller/products/" + id + "/publish")
                                .header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsOnly(200);
        assertThat(jdbc.queryForObject(
                        "select count(distinct first_published_at) from products where first_published_at is not null",
                        Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select status from products where id = ?", String.class, id))
                .isEqualTo("ACTIVE");
    }
}
