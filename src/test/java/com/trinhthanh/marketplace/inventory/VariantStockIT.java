package com.trinhthanh.marketplace.inventory;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Setting a Variant's On-hand quantity (catalog-and-stock, ticket 03, stories 21 and 22). */
@IntegrationTest
@AutoConfigureMockMvc
class VariantStockIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    VariantStockIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private Map<String, @Nullable Object> stock(UUID variant) {
        return jdbc.queryForMap("select available, reserved from stocks where variant_id = ?", variant);
    }

    @Test
    @DisplayName("PUT with a new onHand sets it, and the detail shows it")
    void setsOnHand() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-1", 5);

        // when
        mvc.perform(variantPut(seller, product, variant, variantPutBody("SKU-1", "100000", null, 12)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onHand").value(12));

        // then
        mvc.perform(get("/api/v1/seller/products/" + product).header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.variants[0].onHand").value(12));
        assertThat(stock(variant)).containsEntry("available", 12).containsEntry("reserved", 0);
    }

    @Test
    @DisplayName("A negative onHand is 400 and the stock is unchanged")
    void negativeOnHandIs400() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-1", 5);

        // when / then
        mvc.perform(variantPut(seller, product, variant, variantPutBody("SKU-1", "100000", null, -1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        assertThat(stock(variant)).containsEntry("available", 5);
    }

    @Test
    @DisplayName(
            "onHand below reserved is 409 and changes nothing, not even the SKU; equal to reserved leaves available 0")
    void onHandBelowReservedIs409() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-1", 10);
        jdbc.update("update stocks set available = 6, reserved = 4 where variant_id = ?", variant);

        // when / then
        mvc.perform(variantPut(seller, product, variant, variantPutBody("CHANGED", "5000", null, 3)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVENTORY_ON_HAND_BELOW_RESERVED"));
        assertThat(jdbc.queryForObject("select sku from variants", String.class))
                .isEqualTo("SKU-1");
        assertThat(stock(variant)).containsEntry("available", 6).containsEntry("reserved", 4);

        mvc.perform(variantPut(seller, product, variant, variantPutBody("SKU-1", "100000", null, 4)))
                .andExpect(status().isOk());
        assertThat(stock(variant)).containsEntry("available", 0).containsEntry("reserved", 4);
    }
}
