package com.trinhthanh.marketplace.order.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

import com.trinhthanh.marketplace.order.event.OrderCompletedEvent;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/** Auto-completion (order-lifecycle ticket 08, story 31): the job is called directly; the scheduler wiring isn't tested. */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class AutoCompletionIT {

    private static final Duration SEVEN_DAYS = Duration.ofDays(7);

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;
    private final OrderAutoCompletionJob job;
    private final PaymentApi payments;

    AutoCompletionIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock, OrderAutoCompletionJob job, PaymentApi payments) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
        this.job = job;
        this.payments = payments;
    }

    private UUID shippedOrder() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        return OrderSupport.shipped(mvc, db, listed, 1).order();
    }

    private String status(UUID order) {
        return IdentityDb.text(jdbc, "select status from orders where id = ?::uuid", order.toString());
    }

    @Test
    @DisplayName(
            "Story 31: 7 days and a minute after Shipping the Order completes, its COD line is PAID, the event is published")
    void completesAfterSevenDays(ApplicationEvents events) throws Exception {
        UUID order = shippedOrder();
        clock.advance(SEVEN_DAYS.plusMinutes(1));

        job.run();

        assertThat(status(order)).isEqualTo("COMPLETED");
        assertThat(IdentityDb.text(jdbc, "select status from payment_lines where order_id = ?::uuid", order.toString()))
                .isEqualTo("PAID");
        assertThat(IdentityDb.count(
                        jdbc,
                        "select count(*) from orders where id = ?::uuid and completed_at is not null",
                        order.toString()))
                .isEqualTo(1);
        assertThat(events.stream(OrderCompletedEvent.class)
                        .filter(e -> e.orderId().equals(order)))
                .hasSize(1);
    }

    @Test
    @DisplayName("Story 31: an Order shipped 7 days minus a minute ago stays Shipped")
    void leavesYoungerOrdersShipped(ApplicationEvents events) throws Exception {
        UUID order = shippedOrder();
        clock.advance(SEVEN_DAYS.minusMinutes(1));

        job.run();

        assertThat(status(order)).isEqualTo("SHIPPED");
        assertThat(events.stream(OrderCompletedEvent.class)
                        .filter(e -> e.orderId().equals(order)))
                .isEmpty();
    }

    @Test
    @DisplayName("A run completes at most 100 Orders; the next run takes the rest")
    void completesAtMostOneHundredPerRun() throws Exception {
        UUID order = shippedOrder();
        jdbc.update("""
                with src as (select * from orders where id = ?::uuid),
                     n as (select gen_random_uuid() cid, gen_random_uuid() oid from generate_series(1, 100)),
                     c as (insert into checkouts (id, buyer_id, placed_at, created_at, updated_at, version)
                           select n.cid, src.buyer_id, src.placed_at, src.created_at, src.updated_at, 0
                           from n, src)
                insert into orders (id, checkout_id, shop_id, buyer_id, status, merchandise_total, shipping_fee,
                                    payable_total, currency, recipient_name, recipient_phone, address_line, placed_at,
                                    shipped_at, created_at, updated_at, version)
                select n.oid, n.cid, src.shop_id, src.buyer_id, src.status, src.merchandise_total, src.shipping_fee,
                       src.payable_total, src.currency, src.recipient_name, src.recipient_phone, src.address_line,
                       src.placed_at, src.shipped_at, src.created_at, src.updated_at, 0
                from n, src
                """, order.toString());
        clock.advance(SEVEN_DAYS.plusMinutes(1));

        assertThat(job.run()).isEqualTo(100);
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders where status = 'SHIPPED'"))
                .isEqualTo(1);
        assertThat(job.run()).isEqualTo(1);
        assertThat(job.run()).isZero();
    }

    @Test
    @DisplayName("One Order that fails is logged and the others in the batch still complete")
    void oneFailureDoesntStopTheBatch() throws Exception {
        UUID failing = shippedOrder();
        UUID fine = shippedOrder();
        doThrow(new IllegalStateException("boom"))
                .when((PaymentApi) AopTestUtils.getUltimateTargetObject(payments))
                .collect(eq(failing));
        clock.advance(SEVEN_DAYS.plusMinutes(1));

        assertThat(job.run()).isEqualTo(1);

        assertThat(status(failing)).isEqualTo("SHIPPED");
        assertThat(status(fine)).isEqualTo("COMPLETED");
    }
}
