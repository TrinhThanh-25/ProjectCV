package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.entity.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryConverter {

    public CategoryResponse toResponse(Category category) {
        CategoryResponse categoryResponse = new CategoryResponse();
        categoryResponse.setId(category.getId());
        categoryResponse.setCategoryName(category.getCategoryName());
        categoryResponse.setImageId(category.getImage() == null ? null : category.getImage().getId());
        categoryResponse.setParentId(
            category.getParent() == null ? null : category.getParent().getId()
        );
        return categoryResponse;
    }
}
