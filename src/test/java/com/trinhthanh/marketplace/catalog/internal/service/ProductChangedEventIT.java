package com.trinhthanh.marketplace.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.StorefrontSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Every write to a Product bumps its version, so each snapshot is strictly newer than the one before it. */
@IntegrationTest
@AutoConfigureMockMvc
class ProductChangedEventIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;
    private final ConfirmedImages images;

    ProductChangedEventIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.jdbc = jdbc;
        this.images = new ConfirmedImages(mvc);
    }

    private long version(UUID id) {
        return jdbc.queryForList("select version from products where id = ?", Long.class, id)
                .getFirst();
    }

    @Test
    @DisplayName("Create, Option, Variant, Image, publish and hide each raise the Product's version")
    void everyWriteBumpsVersion() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID image = images.confirmedJpeg(seller);
        List<Long> versions = new ArrayList<>();

        // when each kind of write runs in turn
        UUID id = StorefrontSupport.createProduct(mvc, seller, "Áo version", List.of());
        versions.add(version(id));
        String option = CatalogSupport.createOption(mvc, seller, id, "Size", "S");
        versions.add(version(id));
        mvc.perform(CatalogSupport.variantRequest(
                seller,
                id,
                CatalogSupport.variantBody(
                        List.of(CatalogSupport.valueIds(option).getFirst()), "SKU-" + id, "100000", null, 1)));
        versions.add(version(id));
        StorefrontSupport.rename(mvc, seller, id, "Áo version", List.of(image));
        versions.add(version(id));
        StorefrontSupport.publish(mvc, seller, id);
        versions.add(version(id));
        StorefrontSupport.hide(mvc, seller, id);
        versions.add(version(id));

        // then
        assertThat(versions).doesNotHaveDuplicates().isSorted();
        assertThat(JsonPath.<String>read(
                        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                                "/api/v1/seller/products/" + id)
                                        .header("Authorization", seller.bearer()))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(),
                        "$.status"))
                .isEqualTo("HIDDEN");
    }
}
