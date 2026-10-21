package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.entity.Category;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CategoryConverter {

    public CategoryResponse toResponse(Category category) {
        CategoryResponse categoryResponse = new CategoryResponse();
        categoryResponse.setId(category.getId());
        categoryResponse.setCategoryName(category.getCategoryName());
        categoryResponse.setImageUrl(category.getImageUrl());
        categoryResponse.setParentId(
            category.getParent() == null ? null : category.getParent().getId()
        );
        return categoryResponse;
    }

    public List<CategoryResponse> toResponseList(List<Category> categories) {
        return categories.stream().map(this::toResponse).toList();
    }
}
