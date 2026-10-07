package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.demo.order.entity.Order;
import com.example.demo.shipping.converter.ShipmentConverter;
import com.example.demo.shipping.converter.ShipmentTrackingEventConverter;
import com.example.demo.shipping.entity.Carrier;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import com.example.demo.shipping.enums.ShipmentStatus;
import com.example.demo.shipping.repository.ShipmentRepository;
import com.example.demo.shipping.service.ShippingServiceImpl;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShippingServiceTests {

    @Test
    void orderShippingContainsCarrierAddressAndNewestTrackingEventFirst() {
        ShipmentRepository shipmentRepository = mock(ShipmentRepository.class);
        ShippingServiceImpl shippingService = new ShippingServiceImpl(
                shipmentRepository,
                new ShipmentConverter(new ShipmentTrackingEventConverter())
        );

        Order order = new Order();
        order.setId(10L);
        order.setRecipientNameSnapshot("Trịnh Văn Thành");
        order.setRecipientPhoneSnapshot("(+84) 325 999 446");
        order.setDeliveryAddressSnapshot("Thành phố Hồ Chí Minh");

        Carrier carrier = new Carrier();
        carrier.setId(20L);
        carrier.setCarrierName("SPX Express");

        Shipment shipment = new Shipment();
        shipment.setId(30L);
        shipment.setTrackingNumber("SPXVN065404156608");
        shipment.setShipmentStatus(ShipmentStatus.DELIVERED);
        shipment.setOrder(order);
        shipment.setCarrier(carrier);

        ShipmentTrackingEvent olderEvent = event(
                1L,
                shipment,
                ShipmentStatus.IN_TRANSIT,
                LocalDateTime.of(2026, 8, 19, 7, 6)
        );
        ShipmentTrackingEvent newestEvent = event(
                2L,
                shipment,
                ShipmentStatus.DELIVERED,
                LocalDateTime.of(2026, 8, 19, 9, 28)
        );
        shipment.setTrackingEvents(List.of(olderEvent, newestEvent));
        when(shipmentRepository.findByOrderIdOrderByIdAsc(10L))
                .thenReturn(List.of(shipment));

        var response = shippingService.getShipmentsForOrder(10L).getFirst();

        assertEquals("SPX Express", response.getCarrierName());
        assertEquals("Trịnh Văn Thành", response.getRecipientNameSnapshot());
        assertEquals("Thành phố Hồ Chí Minh", response.getDeliveryAddressSnapshot());
        assertEquals(ShipmentStatus.DELIVERED, response.getTrackingEvents().getFirst().getStatus());
        assertEquals(ShipmentStatus.IN_TRANSIT, response.getTrackingEvents().getLast().getStatus());
    }

    private ShipmentTrackingEvent event(
            Long id,
            Shipment shipment,
            ShipmentStatus status,
            LocalDateTime occurredAt) {
        ShipmentTrackingEvent event = new ShipmentTrackingEvent();
        event.setId(id);
        event.setShipment(shipment);
        event.setStatus(status);
        event.setOccurredAt(occurredAt);
        return event;
    }
}
