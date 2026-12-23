package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.event.ProductChangedEvent;
import com.trinhthanh.marketplace.catalog.internal.entity.Category;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.Variant;
import com.trinhthanh.marketplace.catalog.internal.repository.CategoryRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductOptionRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes the Product's snapshot after a write. Every write holds the Product's row lock, which bumps its version, so
 * the snapshot read here is the one the version names. Call inside the write's transaction, after the write.
 */
@Component
class ProductEvents {

    private final ProductRepository products;
    private final ProductOptionRepository options;
    private final VariantRepository variants;
    private final CategoryRepository categories;
    private final ApplicationEventPublisher publisher;

    ProductEvents(
            ProductRepository products,
            ProductOptionRepository options,
            VariantRepository variants,
            CategoryRepository categories,
            ApplicationEventPublisher publisher) {
        this.products = products;
        this.options = options;
        this.variants = variants;
        this.categories = categories;
        this.publisher = publisher;
    }

    void publish(Product product) {
        products.flush();
        List<ProductChangedEvent.OptionEvent> optionSnapshots = options.findWithValues(product.getId()).stream()
                .map(o -> new ProductChangedEvent.OptionEvent(
                        o.getId(),
                        o.getName(),
                        o.getValues().stream()
                                .map(v -> new ProductChangedEvent.ValueEvent(v.getId(), v.getValue()))
                                .toList()))
                .toList();
        Map<UUID, List<UUID>> valueIds = new HashMap<>();
        for (Object[] row : variants.optionValueIds(product.getId())) {
            valueIds.computeIfAbsent((UUID) row[0], id -> new ArrayList<>()).add((UUID) row[1]);
        }
        List<ProductChangedEvent.VariantEvent> variantSnapshots = new ArrayList<>();
        for (Variant v : variants.findByProductIdOrderById(product.getId())) {
            variantSnapshots.add(new ProductChangedEvent.VariantEvent(
                    v.getId(), valueIds.getOrDefault(v.getId(), List.of()), v.getPrice(), v.getImageId()));
        }
        publisher.publishEvent(new ProductChangedEvent(
                product.getId(),
                product.getShopId(),
                product.getVersion(),
                product.getStatus().name(),
                product.getSlug(),
                product.getName(),
                product.getDescription(),
                categoryPath(product.getCategoryId()),
                product.getImageIds(),
                product.getFirstPublishedAt(),
                optionSnapshots,
                variantSnapshots));
    }

    /** The Category's ancestors, root first, then the Category itself. One query for the whole tree. */
    private List<UUID> categoryPath(UUID categoryId) {
        Map<UUID, Category> byId = new HashMap<>();
        for (Category category : categories.findAllByOrderByPositionAsc()) {
            byId.put(category.getId(), category);
        }
        List<UUID> path = new ArrayList<>();
        for (UUID id = categoryId; id != null; ) {
            path.add(id);
            Category category = byId.get(id);
            id = category == null ? null : category.getParentId();
        }
        Collections.reverse(path);
        return path;
    }
}
