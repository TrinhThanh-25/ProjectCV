package com.example.demo.shipping.dto.response;

import com.example.demo.shipping.enums.ShipmentStatus;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ShipmentTrackingEventResponse {

    private Long id;
    private ShipmentStatus status;
    private String title;
    private String description;
    private String location;
    private LocalDateTime occurredAt;
    private Long shipmentId;
}
