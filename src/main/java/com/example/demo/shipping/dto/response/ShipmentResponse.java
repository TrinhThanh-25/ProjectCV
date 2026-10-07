package com.example.demo.shipping.dto.response;

import java.time.LocalDateTime;
import java.util.List;

import com.example.demo.shipping.enums.ShipmentStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShipmentResponse {
    private Long id;
    private String trackingNumber;
    private ShipmentStatus shipmentStatus;
    private LocalDateTime estimatedDeliveryAt;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private Long orderId;
    private Long carrierId;
    private String carrierName;

    private List<ShipmentTrackingEventResponse> trackingEvents;

    //snapshot address and recipient info
    private String recipientNameSnapshot;
    private String recipientPhoneSnapshot;
    private String deliveryAddressSnapshot;
}
