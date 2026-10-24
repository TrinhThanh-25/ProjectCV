package com.example.demo.shipping.converter;

import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.entity.Shipment;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShipmentConverter {

    private final ShipmentTrackingEventConverter trackingEventConverter;

    public ShipmentConverter(ShipmentTrackingEventConverter trackingEventConverter) {
        this.trackingEventConverter = trackingEventConverter;
    }

    public ShipmentResponse toResponse(Shipment shipment) {
        ShipmentResponse.ShipmentResponseBuilder shipmentResponseBuilder =
            ShipmentResponse.builder()
                .id(shipment.getId())
                .trackingNumber(shipment.getTrackingNumber())
                .shipmentStatus(shipment.getShipmentStatus())
                .estimatedDeliveryAt(shipment.getEstimatedDeliveryAt())
                .shippedAt(shipment.getShippedAt())
                .deliveredAt(shipment.getDeliveredAt())
                .orderId(shipment.getOrder() == null ? null : shipment.getOrder().getId())
                .carrierId(shipment.getCarrier() == null ? null : shipment.getCarrier().getId())
                .carrierName(
                    shipment.getCarrier() == null ? null : shipment.getCarrier().getCarrierName()
                )
                .trackingEvents(
                    trackingEventConverter.toResponseList(shipment.getTrackingEvents())
                );
        if (shipment.getOrder() != null) {
            shipmentResponseBuilder.recipientNameSnapshot(
                shipment.getOrder().getRecipientNameSnapshot()
            );
            shipmentResponseBuilder.recipientPhoneSnapshot(
                shipment.getOrder().getRecipientPhoneSnapshot()
            );
            shipmentResponseBuilder.deliveryAddressSnapshot(
                shipment.getOrder().getDeliveryAddressSnapshot()
            );
        }
        return shipmentResponseBuilder.build();
    }

    public List<ShipmentResponse> toResponseList(List<Shipment> shipments) {
        if (shipments == null) {
            return List.of();
        }
        return shipments.stream().map(this::toResponse).toList();
    }
}
