package com.example.demo.shipping.converter;

import com.example.demo.shipping.dto.response.ShipmentTrackingEventResponse;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShipmentTrackingEventConverter {

    public ShipmentTrackingEventResponse toResponse(ShipmentTrackingEvent event) {
        ShipmentTrackingEventResponse response = new ShipmentTrackingEventResponse();
        response.setId(event.getId());
        response.setStatus(event.getStatus());
        response.setTitle(event.getTitle());
        response.setDescription(event.getDescription());
        response.setLocation(event.getLocation());
        response.setOccurredAt(event.getOccurredAt());
        response.setShipmentId(event.getShipment() == null ? null : event.getShipment().getId());
        return response;
    }

    public List<ShipmentTrackingEventResponse> toResponseList(List<ShipmentTrackingEvent> events) {
        if (events == null) {
            return List.of();
        }
        Comparator<ShipmentTrackingEvent> newestFirst = Comparator
                .comparing(
                        ShipmentTrackingEvent::getOccurredAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
                .thenComparing(
                        ShipmentTrackingEvent::getId,
                        Comparator.nullsLast(Comparator.reverseOrder())
                );
        return events.stream()
                .sorted(newestFirst)
                .map(this::toResponse)
                .toList();
    }

}
