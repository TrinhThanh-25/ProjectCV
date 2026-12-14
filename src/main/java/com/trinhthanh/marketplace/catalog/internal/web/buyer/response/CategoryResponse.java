package com.trinhthanh.marketplace.catalog.internal.web.buyer.response;

import com.trinhthanh.marketplace.catalog.internal.service.CategoryNode;
import java.util.List;
import java.util.UUID;

/** A Category with its children. A leaf has {@code children: []}. */
public record CategoryResponse(UUID id, String name, List<CategoryResponse> children) {

    public CategoryResponse {
        children = List.copyOf(children);
    }

    public static CategoryResponse from(CategoryNode node) {
        return new CategoryResponse(
                node.id(),
                node.name(),
                node.children().stream().map(CategoryResponse::from).toList());
    }
}
