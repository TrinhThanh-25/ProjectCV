package com.example.demo.catalog.dto.response;

import com.example.demo.catalog.enums.ProductStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductResponse {
    private Long id;
    private String productName;
    private String description;
    private ProductStatus productStatus;
    private Long shopId;
    private Long categoryId;
}
