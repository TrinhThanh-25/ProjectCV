package com.example.demo.shipping.controller;

import com.example.demo.shipping.dto.response.CarrierResponse;
import com.example.demo.shipping.dto.response.ShipmentItemResponse;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shipping.dto.response.ShipmentTrackingEventResponse;
import com.example.demo.shipping.service.ShippingService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/shipments")
public class ShippingController {
    private final ShippingService shippingService;

    public ShippingController(ShippingService shippingService) {
        this.shippingService = shippingService;
    }

    @GetMapping
    public ResponseEntity<List<ShipmentResponse>> getShipments() {
        Long userId = null;
        List<ShipmentResponse> shipmentResponses = shippingService.getShipments(userId);
        return ResponseEntity.ok(shipmentResponses);
    }

    @GetMapping("/{shipmentId}")
    public ResponseEntity<ShipmentResponse> getShipmentById(
            @PathVariable Long shipmentId) {
        Long userId = null;
        ShipmentResponse shipmentResponse = shippingService.getShipmentById(userId, shipmentId);
        return ResponseEntity.ok(shipmentResponse);
    }

    @GetMapping("/{shipmentId}/carrier")
    public ResponseEntity<CarrierResponse> getShipmentCarrier(
            @PathVariable Long shipmentId) {
        Long userId = null;
        CarrierResponse carrierResponse = shippingService.getShipmentCarrier(userId, shipmentId);
        return ResponseEntity.ok(carrierResponse);
    }

    @GetMapping("/{shipmentId}/items")
    public ResponseEntity<List<ShipmentItemResponse>> getShipmentItems(
            @PathVariable Long shipmentId) {
        Long userId = null;
        List<ShipmentItemResponse> shipmentItemResponses =
                shippingService.getShipmentItems(userId, shipmentId);
        return ResponseEntity.ok(shipmentItemResponses);
    }

    @GetMapping("/{shipmentId}/tracking-events")
    public ResponseEntity<List<ShipmentTrackingEventResponse>> getShipmentTrackingEvents(
            @PathVariable Long shipmentId) {

        Long userId = null;
        List<ShipmentTrackingEventResponse> responses =
                shippingService.getShipmentTrackingEvents(userId, shipmentId);
        return ResponseEntity.ok(responses);
    }

}
