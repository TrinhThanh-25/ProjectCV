package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantDelete;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, VAR-57/58/59/62 and NEV-51 (P0): a Variant and its Stock row are one business operation
 * (catalog-and-stock spec, concurrency.md). A fault anywhere inside the transaction must leave neither a Variant
 * without Stock nor Stock without a Variant. Faults come from spies that throw at a chosen point.
 */
@IntegrationTest
@AutoConfigureMockMvc
class VariantStockConsistencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    @Autowired
    InventoryApi inventory;

    VariantStockConsistencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    /** The spy itself: {@code inventory} is a transactional proxy around it, and stubbing through the proxy needs a transaction. */
    private InventoryApi spy() {
        return AopTestUtils.getUltimateTargetObject(inventory);
    }

    private int count(String table) {
        Integer n = jdbc.queryForObject("select count(*) from " + table, Integer.class);
        return n == null ? 0 : n;
    }

    private int createStatus(Tokens seller, UUID product, String sku) throws Exception {
        return mvc.perform(variantRequest(seller, product, variantBody(List.of(), sku, "100000", null, 7)))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private void assertNothingCreated() {
        assertThat(count("variants")).as("variants").isZero();
        assertThat(count("stocks")).as("stocks").isZero();
    }

    @Test
    @DisplayName("VAR-57: a fault after the Variant is persisted, before the Stock row, leaves neither")
    void faultBeforeStockCreationLeavesNeither() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        doThrow(new IllegalStateException("fault before the Stock row"))
                .when(spy())
                .create(any(), anyInt());

        // when
        int status = createStatus(seller, product, "SKU-57");

        // then the request failed and nothing was kept
        assertThat(status).isEqualTo(500);
        assertNothingCreated();
    }

    @Test
    @DisplayName(
            "VAR-58: a database error from the Stock insert (same seam as VAR-57, a DB exception type) leaves neither")
    void faultDuringStockInsertLeavesNeither() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        doThrow(new DataIntegrityViolationException("fault during the Stock insert"))
                .when(spy())
                .create(any(), anyInt());

        // when
        int status = createStatus(seller, product, "SKU-58");

        // then
        assertThat(status).isGreaterThanOrEqualTo(400);
        assertNothingCreated();
    }

    @Test
    @DisplayName("VAR-59/NEV-51: a fault after the Stock row is written, before commit, leaves neither")
    void faultAfterStockCreationLeavesNeither() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        doAnswer(MethodGate.throwAfterRealCall(new IllegalStateException("fault after the Stock row")))
                .when(spy())
                .create(any(), anyInt());

        // when
        int status = createStatus(seller, product, "SKU-59");

        // then neither a Variant without Stock nor Stock without a Variant
        assertThat(status).isEqualTo(500);
        assertNothingCreated();
    }

    @Test
    @DisplayName("VAR-62: a fault after the Stock row is deleted, before the Variant delete completes, restores both")
    void faultAfterStockDeletionKeepsVariantAndStock() throws Exception {
        // given a Variant with Stock
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-62", 7);
        doAnswer(MethodGate.throwAfterRealCall(new IllegalStateException("fault after the Stock delete")))
                .when(spy())
                .delete(any());

        // when
        int status = mvc.perform(variantDelete(seller, product, variant))
                .andReturn()
                .getResponse()
                .getStatus();

        // then both are still there, with their quantity
        assertThat(status).isEqualTo(500);
        assertThat(count("variants")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select available + reserved from stocks where variant_id = ?", Integer.class, variant))
                .isEqualTo(7);
    }

    @Test
    @DisplayName("NEV-51: a refused Stock update on a Variant PUT rolls back the SKU and price change too")
    void refusedStockUpdateKeepsTheOldVariantFields() throws Exception {
        // given a Variant with 5 reserved (arranged by SQL), asked to go below it
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-OLD", 7);
        jdbc.update("update stocks set reserved = 5, available = 2 where variant_id = ?", variant);

        // when
        int status = mvc.perform(variantPut(seller, product, variant, variantPutBody("SKU-NEW", "1", null, 4)))
                .andReturn()
                .getResponse()
                .getStatus();

        // then
        assertThat(status).isEqualTo(409);
        assertThat(jdbc.queryForObject("select sku from variants where id = ?", String.class, variant))
                .isEqualTo("SKU-OLD");
        assertThat(jdbc.queryForObject("select available from stocks where variant_id = ?", Integer.class, variant))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("Every Stock write bumps its version: create leaves 0, each On-hand edit adds 1")
    void stockVersionBumpsOnEveryStatement() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-VER", 7);
        assertThat(version(variant)).isZero();

        mvc.perform(variantPut(seller, product, variant, variantPutBody("SKU-VER", "1", null, 9)));
        mvc.perform(variantPut(seller, product, variant, variantPutBody("SKU-VER", "1", null, 3)));

        assertThat(version(variant)).isEqualTo(2);
    }

    private long version(UUID variant) {
        return jdbc.queryForList("select version from stocks where variant_id = ?", Long.class, variant)
                .getFirst();
    }
}
