package com.example.demo.testdata.shipping;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.order.OrderTestData.pendingOrder;

import com.example.demo.order.entity.Order;
import com.example.demo.shipping.entity.Carrier;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.entity.ShipmentItem;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import com.example.demo.shipping.enums.ShipmentStatus;
import java.util.ArrayList;
import java.util.List;

public final class ShippingTestData {

    private ShippingTestData() {}

    public static Carrier carrier() {
        Carrier carrier = new Carrier();
        carrier.setId(18L);
        carrier.setCarrierName("Demo carrier");
        return carrier;
    }

    public static Shipment pendingShipment() {
        Order order = pendingOrder();
        Shipment shipment = new Shipment();
        shipment.setId(19L);
        shipment.setTrackingNumber("TRACK-19");
        shipment.setShipmentStatus(ShipmentStatus.PENDING);
        shipment.setEstimatedDeliveryAt(EVENT_TIME.plusDays(2));
        shipment.setOrder(order);
        shipment.setCarrier(carrier());
        shipment.setTrackingEvents(new ArrayList<>());
        order.getShipments().add(shipment);
        ShipmentItem item = new ShipmentItem();
        item.setId(20L);
        item.setShipment(shipment);
        item.setOrderItem(order.getOrderItems().getFirst());
        item.setQuantity(item.getOrderItem().getQuantity());
        shipment.setShipmentItems(new ArrayList<>(List.of(item)));
        return shipment;
    }

    public static Shipment inTransitShipment() {
        Shipment shipment = pendingShipment();
        shipment.setShipmentStatus(ShipmentStatus.IN_TRANSIT);
        shipment.setShippedAt(EVENT_TIME.plusHours(1));
        return shipment;
    }

    public static Shipment deliveredShipment() {
        Shipment shipment = inTransitShipment();
        shipment.setShipmentStatus(ShipmentStatus.DELIVERED);
        shipment.setDeliveredAt(EVENT_TIME.plusDays(1));
        return shipment;
    }

    public static ShipmentTrackingEvent trackingEvent() {
        Shipment shipment = inTransitShipment();
        ShipmentTrackingEvent event = new ShipmentTrackingEvent();
        event.setId(21L);
        event.setShipment(shipment);
        event.setStatus(ShipmentStatus.IN_TRANSIT);
        event.setTitle("Received at hub");
        event.setDescription("Package received");
        event.setLocation("HCM");
        event.setOccurredAt(EVENT_TIME.plusHours(2));
        shipment.getTrackingEvents().add(event);
        return event;
    }
}
