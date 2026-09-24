package com.example.demo.catalog.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InventoryResponse {
    private Long id;
    private Integer onHandQuantity;
    private Integer reservedQuantity;
    private Long productVariantId;
}
