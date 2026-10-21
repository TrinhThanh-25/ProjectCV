package com.example.demo.catalog.dto.response;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoryResponse {

    private Long id;
    private String categoryName;
    private String imageUrl;
    private Long parentId;
}
