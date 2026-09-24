package com.example.demo.shipping.dto.response;

import com.example.demo.shipping.enums.ShipmentStatus;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShipmentTrackingEventResponse {
    private Long id;
    private ShipmentStatus status;
    private String title;
    private String description;
    private String location;
    private LocalDateTime occurredAt;
    private Long shipmentId;
}
