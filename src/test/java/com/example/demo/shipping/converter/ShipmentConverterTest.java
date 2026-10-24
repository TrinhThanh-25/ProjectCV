package com.example.demo.shipping.converter;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.shipping.ShippingTestData.deliveredShipment;
import static com.example.demo.testdata.shipping.ShippingTestData.trackingEvent;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.dto.response.ShipmentTrackingEventResponse;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import com.example.demo.shipping.enums.ShipmentStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShipmentConverterTest {

    @Mock
    private ShipmentTrackingEventConverter shipmentTrackingEventConverter;

    @InjectMocks
    private ShipmentConverter converter;

    private final Instant time = EVENT_TIME;

    @Test
    void toResponse_shouldMapAllShipmentDatesRecipientAndCarrierFields() {
        Shipment shipment = deliveredShipment();
        ShipmentTrackingEvent event = trackingEvent();
        event.setShipment(shipment);
        shipment.setTrackingEvents(List.of(event));
        List<ShipmentTrackingEventResponse> events = List.of(
            ShipmentTrackingEventResponse.builder().id(21L).title("Delivered").build()
        );
        when(
            shipmentTrackingEventConverter.toResponseList(shipment.getTrackingEvents())
        ).thenReturn(events);

        ShipmentResponse result = converter.toResponse(shipment);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                ShipmentResponse.builder()
                    .id(19L)
                    .trackingNumber("TRACK-19")
                    .shipmentStatus(ShipmentStatus.DELIVERED)
                    .estimatedDeliveryAt(time.plus(2, ChronoUnit.DAYS))
                    .shippedAt(time.plus(1, ChronoUnit.HOURS))
                    .deliveredAt(time.plus(1, ChronoUnit.DAYS))
                    .orderId(6L)
                    .carrierId(18L)
                    .carrierName("Demo carrier")
                    .trackingEvents(events)
                    .recipientNameSnapshot("Alice")
                    .recipientPhoneSnapshot("0901234567")
                    .deliveryAddressSnapshot("123 Main Street")
                    .build()
            );
    }

    @Test
    void toResponseList_shouldMapShipmentsInInputOrder() {
        Shipment first = new Shipment();
        first.setId(9L);
        first.setTrackingNumber("FIRST");
        Shipment second = new Shipment();
        second.setId(2L);
        second.setTrackingNumber("SECOND");
        when(shipmentTrackingEventConverter.toResponseList(null)).thenReturn(List.of());

        List<ShipmentResponse> result = converter.toResponseList(List.of(first, second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    ShipmentResponse.builder()
                        .id(9L)
                        .trackingNumber("FIRST")
                        .trackingEvents(List.of())
                        .build(),
                    ShipmentResponse.builder()
                        .id(2L)
                        .trackingNumber("SECOND")
                        .trackingEvents(List.of())
                        .build()
                )
            );
    }

    @ParameterizedTest(name = "shipments={0}")
    @NullAndEmptySource
    void toResponseList_shouldReturnEmptyList_whenInputIsNullOrEmpty(List<Shipment> shipments) {
        assertThat(converter.toResponseList(shipments)).isEmpty();
    }
}
