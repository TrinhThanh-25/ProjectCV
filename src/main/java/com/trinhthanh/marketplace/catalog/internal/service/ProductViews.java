package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.Variant;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductOptionRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Builds a Product's full view: a constant number of queries, whatever its Options and Variants. */
@Component
class ProductViews {

    private final ProductOptionRepository options;
    private final VariantRepository variants;
    private final InventoryApi inventory;

    ProductViews(ProductOptionRepository options, VariantRepository variants, InventoryApi inventory) {
        this.options = options;
        this.variants = variants;
        this.inventory = inventory;
    }

    /** The Product with its Options and Variants. Call inside a transaction. */
    ProductView of(Product product) {
        List<OptionView> optionViews = options.findWithValues(product.getId()).stream()
                .map(OptionView::from)
                .toList();
        List<Variant> found = variants.findByProductIdOrderById(product.getId());
        Map<UUID, List<UUID>> valueIds = new HashMap<>();
        for (Object[] row : variants.optionValueIds(product.getId())) {
            valueIds.computeIfAbsent((UUID) row[0], id -> new ArrayList<>()).add((UUID) row[1]);
        }
        Map<UUID, Integer> onHand =
                inventory.onHand(found.stream().map(Variant::getId).toList());
        List<VariantView> variantViews = found.stream()
                .map(v -> new VariantView(
                        v.getId(),
                        valueIds.getOrDefault(v.getId(), List.of()).stream()
                                .sorted()
                                .toList(),
                        v.getSku(),
                        v.getPrice(),
                        v.getImageId(),
                        onHand.getOrDefault(v.getId(), 0)))
                .toList();
        return ProductView.from(product, optionViews, variantViews);
    }
}
