package com.example.demo.shipping.converter;

import static com.example.demo.testdata.shipping.ShippingTestData.pendingShipment;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.shipping.dto.response.ShipmentTrackingEventResponse;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import com.example.demo.shipping.enums.ShipmentStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class ShipmentTrackingEventConverterTest {

    private final ShipmentTrackingEventConverter converter = new ShipmentTrackingEventConverter();

    private final Instant time = Instant.parse("2024-12-31T17:00:00Z");

    @Test
    void toResponse_shouldMapAllEventFieldsAndShipmentId() {
        Shipment shipment = pendingShipment();
        shipment.setId(9L);
        ShipmentTrackingEvent event = event(2L, time);
        event.setShipment(shipment);
        event.setStatus(ShipmentStatus.IN_TRANSIT);
        event.setTitle("Received");
        event.setDescription("At hub");
        event.setLocation("HCM");

        ShipmentTrackingEventResponse result = converter.toResponse(event);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                ShipmentTrackingEventResponse.builder()
                    .id(2L)
                    .shipmentId(9L)
                    .status(ShipmentStatus.IN_TRANSIT)
                    .title("Received")
                    .description("At hub")
                    .location("HCM")
                    .occurredAt(time)
                    .build()
            );
    }

    @Test
    void toResponseList_shouldSortByNewestTimeThenDescendingIdWithNullsLast() {
        ShipmentTrackingEvent first = event(1L, time);
        ShipmentTrackingEvent second = event(2L, time);
        ShipmentTrackingEvent latest = event(3L, time.plus(1, ChronoUnit.DAYS));
        ShipmentTrackingEvent undated = event(4L, null);
        ShipmentTrackingEvent noId = event(null, time);
        ShipmentTrackingEvent undatedNoId = event(null, null);
        List<ShipmentTrackingEvent> input = List.of(
            first,
            undated,
            second,
            noId,
            latest,
            undatedNoId
        );

        List<ShipmentTrackingEventResponse> result = converter.toResponseList(input);

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    expected(3L, time.plus(1, ChronoUnit.DAYS)),
                    expected(2L, time),
                    expected(1L, time),
                    expected(null, time),
                    expected(4L, null),
                    expected(null, null)
                )
            );
        assertThat(input).containsExactly(first, undated, second, noId, latest, undatedNoId);
    }

    @ParameterizedTest(name = "events={0}")
    @NullAndEmptySource
    void toResponseList_shouldReturnEmptyList_whenInputIsNullOrEmpty(
        List<ShipmentTrackingEvent> events
    ) {
        assertThat(converter.toResponseList(events)).isEmpty();
    }

    private ShipmentTrackingEvent event(Long id, Instant occurredAt) {
        ShipmentTrackingEvent event = new ShipmentTrackingEvent();
        event.setId(id);
        event.setTitle("Event " + id);
        event.setOccurredAt(occurredAt);
        return event;
    }

    private ShipmentTrackingEventResponse expected(Long id, Instant occurredAt) {
        return ShipmentTrackingEventResponse.builder()
            .id(id)
            .title("Event " + id)
            .occurredAt(occurredAt)
            .build();
    }
}
