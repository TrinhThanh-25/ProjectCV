package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.repository.CategoryRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.text.Slugs;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One attempt to insert a Product, in one transaction. A Slug violation rolls it back and surfaces to
 * {@link ProductService}, which tries once more.
 */
@Service
class ProductWriter {

    private static final Logger log = LoggerFactory.getLogger(ProductWriter.class);

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final ShopApi shops;
    private final MediaApi media;
    private final IdempotencyApi idempotency;
    private final ProductEvents events;

    ProductWriter(
            ProductRepository products,
            CategoryRepository categories,
            ShopApi shops,
            MediaApi media,
            IdempotencyApi idempotency,
            ProductEvents events) {
        this.products = products;
        this.categories = categories;
        this.shops = shops;
        this.media = media;
        this.idempotency = idempotency;
        this.events = events;
    }

    /** With a {@code key}, the key is claimed in this transaction, so a violation rolls it back with the insert. */
    @Transactional
    ProductView insert(UserId caller, ProductDetails details, @Nullable IdempotentRequest key) {
        if (key == null) {
            return insert(caller, details);
        }
        return idempotency.execute(
                IdempotencyApi.scope(caller.value(), "product-create"),
                key,
                ProductView.class,
                () -> insert(caller, details));
    }

    private ProductView insert(UserId caller, ProductDetails details) {
        UUID shopId = shops.sellerShop(caller).id().value();
        requireUsable(caller, details);
        String base = Slugs.base(details.name(), "product");
        String slug = Slugs.lowestFree(base, products.slugsOfBase(base));
        // Flush now so a unique violation happens here, inside the attempt, and not at commit.
        Product product = products.saveAndFlush(Product.create(
                shopId, details.name(), slug, details.description(), details.categoryId(), details.imageIds()));
        events.publish(product);
        log.info("Product {} created in Shop {}", product.getId(), shopId);
        return ProductView.from(product, List.of(), List.of());
    }

    /** The Category must exist and be a leaf, and every Image a confirmed one of the caller's. */
    void requireUsable(UserId caller, ProductDetails details) {
        UUID category = details.categoryId();
        if (!categories.existsById(category) || categories.existsByParentId(category)) {
            throw new DomainException(CatalogErrorCode.CATALOG_CATEGORY_NOT_USABLE);
        }
        media.requireUsable(new HashSet<>(details.imageIds()), caller.value());
    }
}
