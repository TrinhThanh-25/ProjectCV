package com.trinhthanh.marketplace.order.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.confirmReceipt;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerConfirm;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerShip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The status guard of confirm and ship on one Order (ticket 05, NFR 8; contended write path). */
@IntegrationTest
@AutoConfigureMockMvc
class OrderTransitionRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    OrderTransitionRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Parallel confirms of one Order all answer 204 and apply once")
    void parallelConfirmsApplyOnce() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 1);

        List<Integer> statuses = RaceSupport.raceAll(
                6,
                () -> mvc.perform(sellerConfirm(listed.seller(), order))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsOnly(204);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'CONFIRMED'",
                        order.toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Parallel ships of one Order all answer 204 and commit its Stock once")
    void parallelShipsCommitStockOnce() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);
        mvc.perform(sellerConfirm(listed.seller(), order)).andExpect(status().isNoContent());

        List<Integer> statuses = RaceSupport.raceAll(
                6,
                () -> mvc.perform(sellerShip(listed.seller(), order, null))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsOnly(204);
        String variant = listed.variant().toString();
        assertThat(IdentityDb.count(
                        jdbc, "select available + reserved from stocks where variant_id = ?::uuid", variant))
                .isEqualTo(3);
        assertThat(IdentityDb.count(jdbc, "select reserved from stocks where variant_id = ?::uuid", variant))
                .isZero();
    }

    @Test
    @DisplayName("Parallel confirm receipts of one Order all answer 204 and complete it once")
    void parallelConfirmReceiptsCompleteOnce() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.shipped(mvc, db, listed, 1);

        List<Integer> statuses = RaceSupport.raceAll(
                6,
                () -> mvc.perform(confirmReceipt(placed.buyer(), placed.order()))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsOnly(204);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'COMPLETED'",
                        placed.order().toString()))
                .isEqualTo(3);
    }
}
