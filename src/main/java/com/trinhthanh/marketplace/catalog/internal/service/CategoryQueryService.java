package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.internal.entity.Category;
import com.trinhthanh.marketplace.catalog.internal.repository.CategoryRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads of the Category tree. */
@Service
public class CategoryQueryService {

    private final CategoryRepository categories;

    CategoryQueryService(CategoryRepository categories) {
        this.categories = categories;
    }

    /** The whole tree, roots first, each level ordered by {@code position}. One query, however big the tree. */
    @Transactional(readOnly = true)
    public List<CategoryNode> tree() {
        // The rows come ordered by position, so each parent's list is already in order.
        Map<@Nullable UUID, List<Category>> byParent = new HashMap<>();
        for (Category category : categories.findAllByOrderByPositionAsc()) {
            byParent.computeIfAbsent(category.getParentId(), parent -> new ArrayList<>())
                    .add(category);
        }
        return nodes(null, byParent);
    }

    private static List<CategoryNode> nodes(@Nullable UUID parent, Map<@Nullable UUID, List<Category>> byParent) {
        return byParent.getOrDefault(parent, List.of()).stream()
                .map(category ->
                        new CategoryNode(category.getId(), category.getName(), nodes(category.getId(), byParent)))
                .toList();
    }
}
