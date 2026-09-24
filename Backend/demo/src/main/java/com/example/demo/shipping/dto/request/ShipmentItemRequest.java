package com.example.demo.shipping.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShipmentItemRequest {
    private Integer quantity;
    private Long shipmentId;
    private Long orderItemId;
}
