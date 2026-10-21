package com.example.demo.shipping.service;

import static com.example.demo.testdata.common.UniqueTestData.unique;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.shipping.ShippingFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.enums.ShipmentStatus;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ShippingServiceIT extends ServiceIntegrationSupport {

    private ShippingFixtures shipping;

    private OrderFixtures orders;

    @Autowired
    ShippingService service;

    @BeforeEach
    void setUpFixtures() {
        shipping = new ShippingFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
    }

    @Test
    void getShipmentsForOrder_shouldReturnPreexistingShipmentAndTrackingSnapshots() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.SHIPPED);
        Long carrier = shipping.carrier(unique("carrier_"));
        Long shipment = shipping.shipment(
            purchase.orderId(),
            carrier,
            unique("track_"),
            ShipmentStatus.SHIPPED
        );
        shipping.event(
            shipment,
            LocalDateTime.now().minusHours(1),
            ShipmentStatus.SHIPPED,
            "Old event"
        );
        shipping.event(
            shipment,
            LocalDateTime.now().minusMinutes(1),
            ShipmentStatus.IN_TRANSIT,
            "New event"
        );
        ShipmentResponse response = service.getShipmentsForOrder(purchase.orderId()).getFirst();

        assertThat(response.getRecipientNameSnapshot()).isEqualTo("Alice");
        assertThat(response.getTrackingEvents().getFirst().getTitle()).isEqualTo("New event");
        assertThat(response.getCarrierId()).isEqualTo(carrier);
    }

    @Test
    void getShipmentsForOrder_shouldReturnEmptyList_whenOrderHasNoShipments() {
        assertThat(service.getShipmentsForOrder(-1L).isEmpty()).isTrue();
    }
}
