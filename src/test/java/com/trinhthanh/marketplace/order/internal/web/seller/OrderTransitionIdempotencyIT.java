package com.trinhthanh.marketplace.order.internal.web.seller;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.IDEMPOTENCY_KEY;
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
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The optional {@code Idempotency-Key} on confirm and ship (ticket 05, NFR 9). */
@IntegrationTest
@AutoConfigureMockMvc
class OrderTransitionIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    OrderTransitionIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("A confirm replayed under one key answers 204 again and applies once")
    void confirmReplays() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 1);
        String key = UUID.randomUUID().toString();

        mvc.perform(sellerConfirm(listed.seller(), order).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());
        mvc.perform(sellerConfirm(listed.seller(), order).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());

        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'CONFIRMED'",
                        order.toString()))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("A ship replayed under one key answers 204 again and commits Stock once")
    void shipReplays() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);
        mvc.perform(sellerConfirm(listed.seller(), order)).andExpect(status().isNoContent());
        String key = UUID.randomUUID().toString();

        mvc.perform(sellerShip(listed.seller(), order, null).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());
        mvc.perform(sellerShip(listed.seller(), order, null).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());

        assertThat(IdentityDb.count(
                        jdbc,
                        "select available + reserved from stocks where variant_id = ?::uuid",
                        listed.variant().toString()))
                .isEqualTo(3);
    }

    @Test
    @DisplayName("A confirm receipt replayed under one key answers 204 again and applies once")
    void confirmReceiptReplays() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.shipped(mvc, db, listed, 1);
        String key = UUID.randomUUID().toString();

        mvc.perform(confirmReceipt(placed.buyer(), placed.order()).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());
        mvc.perform(confirmReceipt(placed.buyer(), placed.order()).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());

        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'COMPLETED'",
                        placed.order().toString()))
                .isEqualTo(3);
    }

    @Test
    @DisplayName("A Buyer cancel replayed under one key answers 204 again and releases once")
    void buyerCancelReplays() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.placed(mvc, db, listed, 2);
        String key = UUID.randomUUID().toString();

        mvc.perform(buyerCancel(placed.buyer(), placed.order(), null).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());
        mvc.perform(buyerCancel(placed.buyer(), placed.order(), null).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());

        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'CANCELLED'",
                        placed.order().toString()))
                .isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select available from stocks where variant_id = ?::uuid",
                        listed.variant().toString()))
                .isEqualTo(5);
    }

    @Test
    @DisplayName("A Seller cancel replayed under one key answers 204 again and releases once")
    void sellerCancelReplays() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        UUID order = OrderSupport.placedOrder(mvc, db, listed, 2);
        String key = UUID.randomUUID().toString();
        String body = """
                {"reason":"OUT_OF_STOCK"}""";

        mvc.perform(sellerCancel(listed.seller(), order, body).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());
        mvc.perform(sellerCancel(listed.seller(), order, body).header(IDEMPOTENCY_KEY, key))
                .andExpect(status().isNoContent());

        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'CANCELLED'",
                        order.toString()))
                .isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select available from stocks where variant_id = ?::uuid",
                        listed.variant().toString()))
                .isEqualTo(5);
    }
}
