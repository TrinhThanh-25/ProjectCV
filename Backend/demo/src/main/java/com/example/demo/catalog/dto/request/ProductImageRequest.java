package com.example.demo.catalog.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductImageRequest {
    private String imageUrl;
    private Integer displayOrder;
    private Long productId;
}
