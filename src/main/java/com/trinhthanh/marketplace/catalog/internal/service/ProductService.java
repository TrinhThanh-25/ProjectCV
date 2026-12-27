package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.time.Clock;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creating and editing a Seller's Products. Each edit is one transaction that locks the Product row first. */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository products;
    private final ShopApi shops;
    private final ProductViews views;
    private final VariantRepository variants;
    private final ProductLocks locks;
    private final Clock clock;
    private final ProductWriter writer;
    private final ProductEvents events;

    ProductService(
            ProductRepository products,
            ShopApi shops,
            ProductViews views,
            VariantRepository variants,
            ProductLocks locks,
            Clock clock,
            ProductWriter writer,
            ProductEvents events) {
        this.products = products;
        this.shops = shops;
        this.views = views;
        this.variants = variants;
        this.locks = locks;
        this.clock = clock;
        this.writer = writer;
        this.events = events;
    }

    /**
     * Creates a {@code HIDDEN} Product in the caller's Shop. Not transactional itself: each attempt is one transaction
     * in {@link ProductWriter}, so a Slug conflict can be retried once in a fresh one, as Shop create does.
     */
    public ProductView create(UserId caller, ProductDetails details, @Nullable IdempotentRequest key) {
        try {
            return writer.insert(caller, details, key);
        } catch (DataIntegrityViolationException first) {
            if (!violated(first, "uk_products_slug")) {
                throw first;
            }
            // The next attempt picks the next lowest suffix against the winner's Slug.
            return writer.insert(caller, details, key);
        }
    }

    /** Replaces the Product's name, description, Category and Images. */
    @Transactional
    public ProductView replace(UserId caller, UUID productId, ProductDetails details) {
        Product product = locks.lock(caller, productId);
        product.requireImagesFor(details.imageIds());
        writer.requireUsable(caller, details);
        product.replace(details.name(), details.description(), details.categoryId(), details.imageIds());
        products.saveAndFlush(product);
        events.publish(product);
        return views.of(product);
    }

    /** Publishes the Product. Already {@code ACTIVE} changes nothing. */
    @Transactional
    public ProductView publish(UserId caller, UUID productId) {
        var shop = shops.sellerShop(caller);
        UUID shopId = shop.id().value();
        Product product = locks.lockAnyIn(shopId, productId).requireNotArchived();
        if (product.publish(variants.existsByProductId(productId), shop.active(), clock.instant())) {
            products.saveAndFlush(product);
            log.info("Product {} published in Shop {}", productId, shopId);
        }
        events.publish(product);
        return views.of(product);
    }

    /** Hides the Product. Already {@code HIDDEN} changes nothing; an archived one is refused. */
    @Transactional
    public ProductView hide(UserId caller, UUID productId) {
        Product product = locks.lock(caller, productId);
        if (product.hide()) {
            products.saveAndFlush(product);
        }
        events.publish(product);
        return views.of(product);
    }

    /** Archives the Product for good. Already {@code ARCHIVED} changes nothing. */
    @Transactional
    public ProductView archive(UserId caller, UUID productId) {
        Product product = locks.lockAny(caller, productId);
        if (product.archive()) {
            products.saveAndFlush(product);
            log.info("Product {} archived in Shop {}", productId, product.getShopId());
        }
        events.publish(product);
        return views.of(product);
    }

    /** Reads the constraint name Hibernate took from the driver's error, not the message text. */
    private static boolean violated(DataIntegrityViolationException ex, String constraint) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException c) {
                return constraint.equals(c.getConstraintName());
            }
        }
        return false;
    }
}
