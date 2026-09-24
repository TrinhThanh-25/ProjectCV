package com.example.demo.catalog.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductImageResponse {
    private Long id;
    private String imageUrl;
    private Integer displayOrder;
    private Long productId;
}
