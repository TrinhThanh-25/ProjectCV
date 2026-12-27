package com.trinhthanh.marketplace.catalog.internal.service;

import java.util.List;
import java.util.UUID;

/** A Category with its children in {@code position} order. A leaf has none. */
public record CategoryNode(UUID id, String name, List<CategoryNode> children) {

    public CategoryNode {
        children = List.copyOf(children);
    }
}
