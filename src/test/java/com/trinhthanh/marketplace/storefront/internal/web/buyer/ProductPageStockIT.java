package com.trinhthanh.marketplace.storefront.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.StorefrontSupport.awaitPage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CatalogSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.StorefrontSupport;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Stock on the Product page (storefront-browse, ticket 03, story 7). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductPageStockIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ProductPageStockIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private void awaitAvailable(String slug, int available, boolean inStock) {
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            String body = mvc.perform(get("/api/v1/products/" + slug))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(JsonPath.<Integer>read(body, "$.variants[0].available")).isEqualTo(available);
            assertThat(JsonPath.<Boolean>read(body, "$.variants[0].inStock")).isEqualTo(inStock);
        });
    }

    @Test
    @DisplayName(
            "Story 7: On-hand 0 shows available 0 and not in stock, 5 shows 5 and in stock; the sold-out Product stays visible")
    void variantShowsAvailableAndInStock() throws Exception {
        // given a published Product whose only Variant has no stock
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        String created =
                StorefrontSupport.createProductBody(mvc, seller, "Áo stock", List.of(images.confirmedJpeg(seller)));
        UUID id = UUID.fromString(JsonPath.read(created, "$.id"));
        String slug = JsonPath.read(created, "$.slug");
        UUID variant = CatalogSupport.createSimpleVariant(mvc, seller, id, "SKU-" + id, 0);
        StorefrontSupport.publish(mvc, seller, id);

        // then it is sold out but visible
        awaitPage(mvc, slug, 200);
        awaitAvailable(slug, 0, false);

        // when the Seller sets On-hand to 5
        mvc.perform(CatalogSupport.variantPut(
                seller, id, variant, CatalogSupport.variantPutBody("SKU-" + id, "100000", null, 5)));

        // then
        awaitAvailable(slug, 5, true);
    }
}
