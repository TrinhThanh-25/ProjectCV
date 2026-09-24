package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.request.CategoryRequest;
import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.entity.Category;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CategoryConverter {

    public Category toEntity(CategoryRequest categoryRequest) {
        Category category = new Category();
        category.setCategoryName(categoryRequest.getCategoryName());
        return category;
    }

    public CategoryResponse toResponse(Category category) {
        CategoryResponse categoryResponse = new CategoryResponse();
        categoryResponse.setId(category.getId());
        categoryResponse.setCategoryName(category.getCategoryName());
        categoryResponse.setParentId(category.getParent() == null ? null : category.getParent().getId());
        return categoryResponse;
    }

    public List<CategoryResponse> toResponseList(List<Category> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            CategoryRequest categoryRequest,
            Category category
    ) {
        category.setCategoryName(categoryRequest.getCategoryName());
    }
}
