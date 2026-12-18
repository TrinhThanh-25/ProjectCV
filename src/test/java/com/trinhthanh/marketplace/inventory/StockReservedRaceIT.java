package com.trinhthanh.marketplace.inventory;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, STK-24 (P0; STK-19 is {@link StockSetRaceIT}): an On-hand set is parked just before its
 * conditional UPDATE, {@code reserved} rises by SQL (the stand-in for a reservation, which does not exist yet) and
 * commits, then the set resumes. The guard must see the current {@code reserved}, not the value present when the
 * request began (concurrency.md#conditional-updates).
 */
@IntegrationTest
@AutoConfigureMockMvc
class StockReservedRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private @Nullable MethodGate gate;

    @MockitoSpyBean
    InventoryApi inventory;

    StockReservedRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @AfterEach
    void stopWorkers() {
        if (gate != null) {
            gate.release();
        }
        pool.shutdownNow();
    }

    private Map<String, @Nullable Object> stock(UUID variant) {
        return jdbc.queryForMap("select available, reserved from stocks where variant_id = ?", variant);
    }

    private MockHttpServletResponse setWhileReservedRises(int newOnHand) throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-OLD", 10);
        jdbc.update("update stocks set available = 6, reserved = 4 where variant_id = ?", variant);
        MethodGate parked = MethodGate.pauseBefore(call -> true);
        gate = parked;
        doAnswer(parked.answer())
                .when((InventoryApi) AopTestUtils.getUltimateTargetObject(inventory))
                .setOnHand(any(), anyInt());

        // the set is parked before its UPDATE, having been valid against reserved = 4
        Future<MockHttpServletResponse> set = pool.submit(() -> mvc.perform(
                        variantPut(seller, product, variant, variantPutBody("SKU-NEW", "1000", null, newOnHand)))
                .andReturn()
                .getResponse());
        parked.awaitParked();

        // when reserved rises to 8 and commits, then the set resumes
        jdbc.update("update stocks set available = 2, reserved = 8 where variant_id = ?", variant);
        parked.release();
        MockHttpServletResponse response = set.get(30, TimeUnit.SECONDS);
        lastVariant = variant;
        return response;
    }

    private @Nullable UUID lastVariant;

    @Test
    @DisplayName("STK-24: a set below the reserved quantity that rose meanwhile is refused 409, and changes nothing")
    void setBelowTheNewReservedIsRefused() throws Exception {
        // when
        MockHttpServletResponse response = setWhileReservedRises(5);

        // then
        UUID variant = Objects.requireNonNull(lastVariant);
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                .isEqualTo("INVENTORY_ON_HAND_BELOW_RESERVED");
        assertThat(stock(variant)).containsEntry("available", 2).containsEntry("reserved", 8);
        assertThat(jdbc.queryForObject("select sku from variants where id = ?", String.class, variant))
                .as("the refused set rolls the SKU change back too")
                .isEqualTo("SKU-OLD");
    }

    @Test
    @DisplayName("STK-24: a set at or above the new reserved quantity is applied against it: available = onHand - 8")
    void setAboveTheNewReservedUsesTheCurrentReserved() throws Exception {
        // when
        MockHttpServletResponse response = setWhileReservedRises(9);

        // then available follows the reserved the UPDATE saw, never a stale 9 - 4 = 5
        UUID variant = Objects.requireNonNull(lastVariant);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(stock(variant)).containsEntry("available", 1).containsEntry("reserved", 8);
    }
}
