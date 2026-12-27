package com.trinhthanh.marketplace.catalog.internal.web.buyer.controller;

import com.trinhthanh.marketplace.catalog.internal.service.CategoryQueryService;
import com.trinhthanh.marketplace.catalog.internal.web.buyer.response.CategoryResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The public Category tree: anyone reads it, signed in or not. */
@RestController
@RequestMapping("/api/v1/categories")
class CategoryController {

    private final CategoryQueryService categories;

    CategoryController(CategoryQueryService categories) {
        this.categories = categories;
    }

    @GetMapping
    List<CategoryResponse> tree() {
        return categories.tree().stream().map(CategoryResponse::from).toList();
    }
}
