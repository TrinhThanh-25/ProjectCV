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
        ShipmentResponse shipmentResponse = new ShipmentResponse();
        shipmentResponse.setId(shipment.getId());
        shipmentResponse.setTrackingNumber(shipment.getTrackingNumber());
        shipmentResponse.setShipmentStatus(shipment.getShipmentStatus());
        shipmentResponse.setEstimatedDeliveryAt(shipment.getEstimatedDeliveryAt());
        shipmentResponse.setShippedAt(shipment.getShippedAt());
        shipmentResponse.setDeliveredAt(shipment.getDeliveredAt());
        shipmentResponse.setOrderId(shipment.getOrder() == null ? null : shipment.getOrder().getId());
        shipmentResponse.setCarrierId(shipment.getCarrier() == null ? null : shipment.getCarrier().getId());
        shipmentResponse.setCarrierName(
                shipment.getCarrier() == null ? null : shipment.getCarrier().getCarrierName()
        );
        shipmentResponse.setTrackingEvents(
                trackingEventConverter.toResponseList(shipment.getTrackingEvents())
        );
        if (shipment.getOrder() != null) {
            shipmentResponse.setRecipientNameSnapshot(
                    shipment.getOrder().getRecipientNameSnapshot()
            );
            shipmentResponse.setRecipientPhoneSnapshot(
                    shipment.getOrder().getRecipientPhoneSnapshot()
            );
            shipmentResponse.setDeliveryAddressSnapshot(
                    shipment.getOrder().getDeliveryAddressSnapshot()
            );
        }
        return shipmentResponse;
    }

    public List<ShipmentResponse> toResponseList(List<Shipment> shipments) {
        if (shipments == null) {
            return List.of();
        }
        return shipments.stream().map(this::toResponse).toList();
    }

}
