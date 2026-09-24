package com.example.demo.shipping.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShipmentItemResponse {
    private Long id;
    private Integer quantity;
    private Long shipmentId;
    private Long orderItemId;
}
