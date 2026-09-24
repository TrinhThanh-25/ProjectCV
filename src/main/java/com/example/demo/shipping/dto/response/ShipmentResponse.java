package com.example.demo.shipping.dto.response;

import com.example.demo.shipping.enums.ShipmentStatus;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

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
}
