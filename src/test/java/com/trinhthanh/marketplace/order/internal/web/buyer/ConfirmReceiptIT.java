package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.confirmReceipt;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.orderDetail;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerConfirm;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerOrderDetail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.order.event.OrderCompletedEvent;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/** Confirm receipt (order-lifecycle ticket 06, stories 25–26). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class ConfirmReceiptIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ConfirmReceiptIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Story 25: confirming receipt completes the Order and collects its COD line")
    void completesAndCollects() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.shipped(mvc, db, listed, 1);

        mvc.perform(confirmReceipt(placed.buyer(), placed.order())).andExpect(status().isNoContent());

        String body = mvc.perform(orderDetail(placed.buyer(), placed.order()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(JsonPath.<String>read(body, "$.completedAt")).isNotNull();
        assertThat(JsonPath.<String>read(body, "$.payment.status")).isEqualTo("PAID");
        mvc.perform(sellerOrderDetail(listed.seller(), placed.order()))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    @DisplayName("Story 25: confirming receipt publishes one OrderCompletedEvent with the items")
    void publishesOrderCompleted(ApplicationEvents events) throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.shipped(mvc, db, listed, 2);

        mvc.perform(confirmReceipt(placed.buyer(), placed.order())).andExpect(status().isNoContent());

        assertThat(events.stream(OrderCompletedEvent.class)
                        .filter(event -> event.orderId().equals(placed.order())))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.items()).hasSize(1);
                    assertThat(event.items().get(0).variantId()).isEqualTo(listed.variant());
                    assertThat(event.items().get(0).quantity()).isEqualTo(2);
                });
    }

    @Test
    @DisplayName("Story 26: before Shipping it answers 409 ORDER_INVALID_TRANSITION and changes nothing")
    void beforeShippingIs409(ApplicationEvents events) throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Placed placed = OrderSupport.placed(mvc, db, listed, 1);

        mvc.perform(confirmReceipt(placed.buyer(), placed.order()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_INVALID_TRANSITION"));
        mvc.perform(sellerConfirm(listed.seller(), placed.order())).andExpect(status().isNoContent());
        mvc.perform(confirmReceipt(placed.buyer(), placed.order())).andExpect(status().isConflict());

        mvc.perform(orderDetail(placed.buyer(), placed.order()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertThat(events.stream(OrderCompletedEvent.class)
                        .filter(event -> event.orderId().equals(placed.order())))
                .isEmpty();
    }

    @Test
    @DisplayName("Story 26: a repeat answers 204, changes nothing and publishes one event")
    void repeatIs204WithOneEvent(ApplicationEvents events) throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.shipped(mvc, db, listed, 1);

        mvc.perform(confirmReceipt(placed.buyer(), placed.order())).andExpect(status().isNoContent());
        mvc.perform(confirmReceipt(placed.buyer(), placed.order())).andExpect(status().isNoContent());

        assertThat(events.stream(OrderCompletedEvent.class)
                        .filter(event -> event.orderId().equals(placed.order())))
                .hasSize(1);
    }

    @Test
    @DisplayName("Another Buyer's Order and an unknown Order are 404")
    void otherBuyersOrderIs404() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.shipped(mvc, db, listed, 1);
        var stranger = OrderSupport.verifiedBuyer(mvc, db);

        mvc.perform(confirmReceipt(stranger, placed.order()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        mvc.perform(confirmReceipt(placed.buyer(), UUID.randomUUID())).andExpect(status().isNotFound());

        mvc.perform(orderDetail(placed.buyer(), placed.order()))
                .andExpect(jsonPath("$.status").value("SHIPPED"));
    }
}
