package com.example.demo.catalog.dto.request;

import com.example.demo.catalog.enums.ProductStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductRequest {
    private String productName;
    private String description;
    private ProductStatus productStatus;
    private Long categoryId;
}
