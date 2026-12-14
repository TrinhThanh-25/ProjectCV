package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.ProductOption;
import com.trinhthanh.marketplace.catalog.internal.entity.Variant;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductOptionRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One attempt to write a Variant and its Stock, in one transaction. A unique violation rolls it back and surfaces to
 * {@link VariantService}, which says what it means.
 */
@Service
class VariantWriter {

    private static final Logger log = LoggerFactory.getLogger(VariantWriter.class);
    static final int MAX_VARIANTS = 100;

    private final ProductLocks locks;
    private final ProductOptionRepository options;
    private final VariantRepository variants;
    private final InventoryApi inventory;
    private final MediaApi media;

    VariantWriter(
            ProductLocks locks,
            ProductOptionRepository options,
            VariantRepository variants,
            InventoryApi inventory,
            MediaApi media) {
        this.locks = locks;
        this.options = options;
        this.variants = variants;
        this.inventory = inventory;
        this.media = media;
    }

    @Transactional
    VariantView create(UserId caller, UUID productId, VariantDetails details) {
        Product product = locks.lock(caller, productId);
        requireCombination(product, details.optionValueIds());
        if (variants.countByProductId(product.getId()) >= MAX_VARIANTS) {
            throw new DomainException(CatalogErrorCode.CATALOG_LIMIT_EXCEEDED);
        }
        requireUsableImage(caller, details);
        String key =
                details.optionValueIds().stream().map(UUID::toString).sorted().collect(Collectors.joining(","));
        // Flush now so a unique violation happens here, inside the attempt, and not at commit.
        Variant variant = variants.saveAndFlush(Variant.create(
                product.getId(),
                product.getShopId(),
                details.sku(),
                details.price(),
                details.imageId(),
                key,
                details.optionValueIds()));
        inventory.create(variant.getId(), details.onHand());
        log.info("Variant {} created on Product {}", variant.getId(), product.getId());
        return view(variant, details.onHand());
    }

    @Transactional
    VariantView replace(UserId caller, UUID productId, UUID variantId, VariantDetails details) {
        Product product = locks.lock(caller, productId);
        Variant variant =
                variants.findByIdAndProductId(variantId, product.getId()).orElseThrow(ProductLocks::notFound);
        requireUsableImage(caller, details);
        variant.replace(details.sku(), details.price(), details.imageId());
        variants.saveAndFlush(variant);
        // The conditional UPDATE decides the 409: it rolls the Variant row back too, so a refusal changes nothing.
        inventory.setOnHand(variant.getId(), details.onHand());
        return view(variant, details.onHand());
    }

    @Transactional
    void delete(UserId caller, UUID productId, UUID variantId) {
        Product product = locks.lock(caller, productId);
        Variant variant =
                variants.findByIdAndProductId(variantId, product.getId()).orElseThrow(ProductLocks::notFound);
        if (product.getFirstPublishedAt() != null) {
            throw new DomainException(CatalogErrorCode.CATALOG_VARIANT_PUBLISHED);
        }
        variants.delete(variant);
        inventory.delete(variant.getId());
        log.info("Variant {} deleted from Product {}", variant.getId(), product.getId());
    }

    private static VariantView view(Variant variant, int onHand) {
        return new VariantView(
                variant.getId(),
                variant.getOptionValueIds().stream().sorted().toList(),
                variant.getSku(),
                variant.getPrice(),
                variant.getImageId(),
                onHand);
    }

    /** Exactly one value of each of the Product's Options, and nothing else. */
    private void requireCombination(Product product, List<UUID> picked) {
        List<ProductOption> productOptions = options.findWithValues(product.getId());
        Map<UUID, UUID> optionOfValue = new HashMap<>();
        for (ProductOption option : productOptions) {
            option.getValues().forEach(value -> optionOfValue.put(value.getId(), option.getId()));
        }
        Set<UUID> optionsHit = new HashSet<>();
        for (UUID value : new HashSet<>(picked)) {
            UUID option = optionOfValue.get(value);
            if (option == null) {
                throw new DomainException(CatalogErrorCode.CATALOG_COMBINATION_INVALID);
            }
            optionsHit.add(option);
        }
        if (picked.size() != productOptions.size() || optionsHit.size() != productOptions.size()) {
            throw new DomainException(CatalogErrorCode.CATALOG_COMBINATION_INVALID);
        }
    }

    private void requireUsableImage(UserId caller, VariantDetails details) {
        if (details.imageId() != null) {
            media.requireUsable(Set.of(details.imageId()), caller.value());
        }
    }
}
