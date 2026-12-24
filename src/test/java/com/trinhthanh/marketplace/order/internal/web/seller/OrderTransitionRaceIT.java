package com.trinhthanh.marketplace.order.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyerCancel;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.confirmReceipt;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerCancel;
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

    private static final String SELLER_REASON = """
            {"reason":"OUT_OF_STOCK"}""";

    @Test
    @DisplayName("A confirm racing a Buyer cancel applies exactly one, and Stock and line agree with the winner")
    void confirmRacingBuyerCancelAppliesOne() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.placed(mvc, db, listed, 2);

        List<Integer> statuses = RaceSupport.raceAll(List.of(
                () -> mvc.perform(sellerConfirm(listed.seller(), placed.order()))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(buyerCancel(placed.buyer(), placed.order(), null))
                        .andReturn()
                        .getResponse()
                        .getStatus()));

        assertThat(statuses).containsAnyOf(204).allMatch(code -> code == 204 || code == 409);
        String id = placed.order().toString();
        String finalStatus = jdbc.queryForObject("select status from orders where id = ?::uuid", String.class, id);
        String line =
                jdbc.queryForObject("select status from payment_lines where order_id = ?::uuid", String.class, id);
        int available = IdentityDb.count(
                jdbc,
                "select available from stocks where variant_id = ?::uuid",
                listed.variant().toString());
        if ("CANCELLED".equals(finalStatus)) {
            assertThat(line).isEqualTo("VOIDED");
            assertThat(available).isEqualTo(5);
        } else {
            assertThat(finalStatus).isEqualTo("CONFIRMED");
            assertThat(line).isEqualTo("UNPAID");
            assertThat(available).isEqualTo(3);
        }
    }

    @Test
    @DisplayName("A ship racing a Seller cancel applies exactly one, and Stock and line agree with the winner")
    void shipRacingSellerCancelAppliesOne() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);
        mvc.perform(sellerConfirm(listed.seller(), order)).andExpect(status().isNoContent());

        List<Integer> statuses = RaceSupport.raceAll(List.of(
                () -> mvc.perform(sellerShip(listed.seller(), order, null))
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> mvc.perform(sellerCancel(listed.seller(), order, SELLER_REASON))
                        .andReturn()
                        .getResponse()
                        .getStatus()));

        assertThat(statuses).containsAnyOf(204).allMatch(code -> code == 204 || code == 409);
        String id = order.toString();
        String finalStatus = jdbc.queryForObject("select status from orders where id = ?::uuid", String.class, id);
        String variant = listed.variant().toString();
        int onHand =
                IdentityDb.count(jdbc, "select available + reserved from stocks where variant_id = ?::uuid", variant);
        if ("CANCELLED".equals(finalStatus)) {
            assertThat(onHand).isEqualTo(5);
            assertThat(IdentityDb.count(jdbc, "select available from stocks where variant_id = ?::uuid", variant))
                    .isEqualTo(5);
        } else {
            assertThat(finalStatus).isEqualTo("SHIPPED");
            assertThat(onHand).isEqualTo(3);
        }
    }

    @Test
    @DisplayName("Parallel cancels of one Order answer 204, release its Stock once and void its line once")
    void parallelCancelsReleaseOnce() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);

        List<Integer> statuses = RaceSupport.raceAll(
                6,
                () -> mvc.perform(sellerCancel(listed.seller(), order, SELLER_REASON))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(statuses).containsOnly(204);
        String variant = listed.variant().toString();
        assertThat(IdentityDb.count(jdbc, "select available from stocks where variant_id = ?::uuid", variant))
                .isEqualTo(5);
        assertThat(IdentityDb.count(jdbc, "select reserved from stocks where variant_id = ?::uuid", variant))
                .isZero();
        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'CANCELLED'",
                        order.toString()))
                .isEqualTo(1);
    }
}
