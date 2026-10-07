package com.example.demo.catalog.dto.response;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductResponse extends ProductCardResponse {
    private String description;
    private List<String> imageUrls;
    private Long shopId;
    private Long categoryId;
}
