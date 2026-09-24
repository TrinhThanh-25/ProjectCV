package com.example.demo.shipping.converter;

import com.example.demo.shipping.dto.request.ShipmentRequest;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.entity.Shipment;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ShipmentConverter {

    public Shipment toEntity(ShipmentRequest shipmentRequest) {
        Shipment shipment = new Shipment();
        shipment.setTrackingNumber(shipmentRequest.getTrackingNumber());
        shipment.setShipmentStatus(shipmentRequest.getShipmentStatus());
        shipment.setEstimatedDeliveryAt(shipmentRequest.getEstimatedDeliveryAt());
        shipment.setShippedAt(shipmentRequest.getShippedAt());
        shipment.setDeliveredAt(shipmentRequest.getDeliveredAt());
        return shipment;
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
        return shipmentResponse;
    }

    public List<ShipmentResponse> toResponseList(List<Shipment> shipments) {
        return shipments.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ShipmentRequest shipmentRequest,
            Shipment shipment
    ) {
        shipment.setTrackingNumber(shipmentRequest.getTrackingNumber());
        shipment.setShipmentStatus(shipmentRequest.getShipmentStatus());
        shipment.setEstimatedDeliveryAt(shipmentRequest.getEstimatedDeliveryAt());
        shipment.setShippedAt(shipmentRequest.getShippedAt());
        shipment.setDeliveredAt(shipmentRequest.getDeliveredAt());
    }
}
