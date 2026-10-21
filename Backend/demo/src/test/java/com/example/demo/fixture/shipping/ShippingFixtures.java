package com.example.demo.fixture.shipping;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.shipping.entity.Carrier;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.entity.ShipmentItem;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import com.example.demo.shipping.enums.ShipmentStatus;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.transaction.PlatformTransactionManager;

public final class ShippingFixtures extends JpaFixtureSupport {

    public ShippingFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long carrier(String name) {
        return persistFixture(() -> {
            Carrier carrier = new Carrier();
            carrier.setCarrierName(name);
            entityManager.persist(carrier);
            return carrier.getId();
        });
    }

    public Long shipment(
        Long orderId,
        Long carrierId,
        String trackingNumber,
        ShipmentStatus status
    ) {
        return persistFixture(() -> {
            Order order = entityManager.find(Order.class, orderId);
            OrderItem orderItem = order.getOrderItems().getFirst();
            Shipment shipment = new Shipment();
            shipment.setOrder(order);
            shipment.setCarrier(entityManager.getReference(Carrier.class, carrierId));
            shipment.setTrackingNumber(trackingNumber);
            shipment.setShipmentStatus(status);
            ShipmentItem item = new ShipmentItem();
            item.setShipment(shipment);
            item.setOrderItem(orderItem);
            item.setQuantity(1);
            shipment.setShipmentItems(new ArrayList<>(List.of(item)));
            entityManager.persist(shipment);
            entityManager.persist(item);
            return shipment.getId();
        });
    }

    public Long event(
        Long shipmentId,
        LocalDateTime occurredAt,
        ShipmentStatus status,
        String title
    ) {
        return persistFixture(() -> {
            ShipmentTrackingEvent event = new ShipmentTrackingEvent();
            event.setShipment(entityManager.getReference(Shipment.class, shipmentId));
            event.setOccurredAt(occurredAt);
            event.setStatus(status);
            event.setTitle(title);
            entityManager.persist(event);
            return event.getId();
        });
    }
}
