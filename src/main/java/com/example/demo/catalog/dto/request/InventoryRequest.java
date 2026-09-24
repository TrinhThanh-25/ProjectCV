package com.example.demo.catalog.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InventoryRequest {
    private Integer onHandQuantity;
    private Integer reservedQuantity;
    private Long productVariantId;
}
