package com.example.demo.shipping.repository;

import static com.example.demo.testdata.common.UniqueTestData.unique;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.shipping.ShippingFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.enums.ShipmentStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ShipmentRepositoryIT extends RepositoryIntegrationSupport {

    private ShippingFixtures shipping;

    private OrderFixtures orders;

    @Autowired
    ShipmentRepository repository;

    @BeforeEach
    void setUpFixtures() {
        shipping = new ShippingFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
    }

    @Test
    void findByOrderIdOrderByIdAsc_shouldFetchOrderedShipmentsAndAssociations() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.SHIPPED);
        Long carrier = shipping.carrier(unique("carrier_"));
        Long first = shipping.shipment(
            purchase.orderId(),
            carrier,
            unique("track_"),
            ShipmentStatus.SHIPPED
        );
        Long second = shipping.shipment(
            purchase.orderId(),
            carrier,
            unique("track_"),
            ShipmentStatus.PENDING
        );
        shipping.event(first, LocalDateTime.now(), ShipmentStatus.SHIPPED, "Dispatched");
        List<Shipment> shipments = repository.findByOrderIdOrderByIdAsc(purchase.orderId());

        assertThat(shipments.stream().map(Shipment::getId).toList()).isEqualTo(
            List.of(first, second)
        );

        Shipment shipment = shipments.getFirst();

        assertThat(Hibernate.isInitialized(shipment.getCarrier())).isTrue();
        assertThat(Hibernate.isInitialized(shipment.getOrder())).isTrue();
        assertThat(Hibernate.isInitialized(shipment.getTrackingEvents())).isTrue();

        entityManager.detach(shipment);

        assertThat(shipment.getTrackingEvents().getFirst().getTitle()).isEqualTo("Dispatched");
    }

    @Test
    void findByOrderIdOrderByIdAsc_shouldReturnEmpty_whenOrderHasNoShipments() {
        assertThat(repository.findByOrderIdOrderByIdAsc(-1L).isEmpty()).isTrue();
    }
}
