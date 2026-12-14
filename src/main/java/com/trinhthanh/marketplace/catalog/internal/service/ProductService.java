package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
import com.trinhthanh.marketplace.catalog.internal.repository.CategoryRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.VariantRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creating and editing a Seller's Products. Each call is one transaction that locks the Product row first. */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final ShopApi shops;
    private final MediaApi media;
    private final ProductViews views;
    private final VariantRepository variants;
    private final ProductLocks locks;
    private final Clock clock;

    ProductService(
            ProductRepository products,
            CategoryRepository categories,
            ShopApi shops,
            MediaApi media,
            ProductViews views,
            VariantRepository variants,
            ProductLocks locks,
            Clock clock) {
        this.products = products;
        this.categories = categories;
        this.shops = shops;
        this.media = media;
        this.views = views;
        this.variants = variants;
        this.locks = locks;
        this.clock = clock;
    }

    /** Creates a {@code HIDDEN} Product in the caller's Shop. */
    @Transactional
    public ProductView create(UserId caller, ProductDetails details) {
        UUID shopId = shops.sellerShop(caller).id().value();
        requireUsable(caller, details);
        Product product = products.saveAndFlush(Product.create(
                shopId, details.name(), details.description(), details.categoryId(), details.imageIds()));
        log.info("Product {} created in Shop {}", product.getId(), shopId);
        return ProductView.from(product, List.of(), List.of());
    }

    /** Replaces the Product's name, description, Category and Images. */
    @Transactional
    public ProductView replace(UserId caller, UUID productId, ProductDetails details) {
        UUID shopId = shops.sellerShop(caller).id().value();
        Product product = ProductLocks.requireNotArchived(
                products.lockByIdAndShopId(productId, shopId).orElseThrow(ProductLocks::notFound));
        if (product.getStatus() == ProductStatus.ACTIVE && details.imageIds().isEmpty()) {
            throw new DomainException(CatalogErrorCode.CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE);
        }
        requireUsable(caller, details);
        product.replace(details.name(), details.description(), details.categoryId(), details.imageIds());
        return views.of(products.saveAndFlush(product));
    }

    /** Publishes the Product. Already {@code ACTIVE} changes nothing. */
    @Transactional
    public ProductView publish(UserId caller, UUID productId) {
        var shop = shops.sellerShop(caller);
        UUID shopId = shop.id().value();
        Product product = ProductLocks.requireNotArchived(
                products.lockByIdAndShopId(productId, shopId).orElseThrow(ProductLocks::notFound));
        if (product.getStatus() == ProductStatus.ACTIVE) {
            return views.of(product);
        }
        if (!variants.existsByProductId(productId)) {
            throw notPublishable("add a Variant");
        }
        if (product.getImageIds().isEmpty()) {
            throw notPublishable("add an Image");
        }
        if (!shop.active()) {
            throw notPublishable("reactivate the Shop");
        }
        products.stampFirstPublication(productId, clock.instant());
        Product fresh = products.findById(productId).orElseThrow(ProductLocks::notFound);
        fresh.activate();
        log.info("Product {} published in Shop {}", productId, shopId);
        return views.of(products.saveAndFlush(fresh));
    }

    /** Hides the Product. Already {@code HIDDEN} changes nothing; an archived one is refused. */
    @Transactional
    public ProductView hide(UserId caller, UUID productId) {
        Product product = locks.lock(caller, productId);
        if (product.getStatus() == ProductStatus.ACTIVE) {
            product.hide();
            products.saveAndFlush(product);
        }
        return views.of(product);
    }

    /** Archives the Product for good. Already {@code ARCHIVED} changes nothing. */
    @Transactional
    public ProductView archive(UserId caller, UUID productId) {
        Product product = locks.lockAny(caller, productId);
        if (product.getStatus() != ProductStatus.ARCHIVED) {
            product.archive();
            products.saveAndFlush(product);
            log.info("Product {} archived in Shop {}", productId, product.getShopId());
        }
        return views.of(product);
    }

    private static DomainException notPublishable(String todo) {
        return new DomainException(
                CatalogErrorCode.CATALOG_PRODUCT_NOT_PUBLISHABLE,
                "The Product cannot be published: " + todo + " first.");
    }

    /** The Category must exist and be a leaf, and every Image a confirmed one of the caller's. */
    private void requireUsable(UserId caller, ProductDetails details) {
        UUID category = details.categoryId();
        if (!categories.existsById(category) || categories.existsByParentId(category)) {
            throw new DomainException(CatalogErrorCode.CATALOG_CATEGORY_NOT_USABLE);
        }
        media.requireUsable(new HashSet<>(details.imageIds()), caller.value());
    }
}
