package com.example.demo.shipping.converter;

import com.example.demo.shipping.dto.request.ShipmentTrackingEventRequest;
import com.example.demo.shipping.dto.response.ShipmentTrackingEventResponse;
import com.example.demo.shipping.entity.ShipmentTrackingEvent;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShipmentTrackingEventConverter {

    public ShipmentTrackingEvent toEntity(ShipmentTrackingEventRequest request) {
        ShipmentTrackingEvent event = new ShipmentTrackingEvent();
        event.setStatus(request.getStatus());
        event.setTitle(request.getTitle());
        event.setDescription(request.getDescription());
        event.setLocation(request.getLocation());
        event.setOccurredAt(request.getOccurredAt());
        return event;
    }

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
        return events.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ShipmentTrackingEventRequest request,
            ShipmentTrackingEvent event) {

        event.setStatus(request.getStatus());
        event.setTitle(request.getTitle());
        event.setDescription(request.getDescription());
        event.setLocation(request.getLocation());
        event.setOccurredAt(request.getOccurredAt());
    }
}
