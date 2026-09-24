package com.example.demo.shipping.service;

import com.example.demo.shipping.dto.response.CarrierResponse;
import com.example.demo.shipping.dto.response.ShipmentItemResponse;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.dto.response.ShipmentTrackingEventResponse;
import java.util.List;

public interface ShippingService {
    List<ShipmentResponse> getOrderShipments(Long userId, Long orderId);

    List<ShipmentResponse> getShipments(Long userId);

    ShipmentResponse getShipmentById(Long userId, Long shipmentId);

    CarrierResponse getShipmentCarrier(Long userId, Long shipmentId);

    List<ShipmentItemResponse> getShipmentItems(Long userId, Long shipmentId);

    List<ShipmentTrackingEventResponse> getShipmentTrackingEvents(Long userId, Long shipmentId);
}
