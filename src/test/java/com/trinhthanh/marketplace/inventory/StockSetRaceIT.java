package com.trinhthanh.marketplace.inventory;

import static com.trinhthanh.marketplace.testsupport.CatalogSupport.createSimpleVariant;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPut;
import static com.trinhthanh.marketplace.testsupport.CatalogSupport.variantPutBody;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Concurrent On-hand sets against a non-zero {@code reserved} (ticket 03, stories 21 and 22). */
@IntegrationTest
@AutoConfigureMockMvc
class StockSetRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    StockSetRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("Concurrent sets never take available below 0, and the end state is one of the values sent")
    void concurrentSetsKeepStockConsistent() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID product = SellerSupport.createProduct(mvc, seller, "Áo");
        UUID variant = createSimpleVariant(mvc, seller, product, "SKU-1", 10);
        jdbc.update("update stocks set available = 6, reserved = 4 where variant_id = ?", variant);
        List<Integer> sent = List.of(0, 3, 4, 5, 9, 20, 2, 12);
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int onHand : sent) {
            attempts.add(() -> mvc.perform(
                            variantPut(seller, product, variant, variantPutBody("SKU-1", "1000", null, onHand)))
                    .andReturn()
                    .getResponse()
                    .getStatus());
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(attempts);

        // then
        for (int i = 0; i < sent.size(); i++) {
            assertThat(statuses.get(i)).isEqualTo(sent.get(i) < 4 ? 409 : 200);
        }
        Map<String, @Nullable Object> stock =
                jdbc.queryForMap("select available, reserved from stocks where variant_id = ?", variant);
        int available = ((Number) java.util.Objects.requireNonNull(stock.get("available"))).intValue();
        assertThat(available).isNotNegative();
        assertThat(stock).containsEntry("reserved", 4);
        assertThat(available + 4).isIn(4, 5, 9, 20, 12);
    }
}
