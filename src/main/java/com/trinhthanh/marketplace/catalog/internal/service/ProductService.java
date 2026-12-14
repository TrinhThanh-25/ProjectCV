package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.repository.CategoryRepository;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shop.api.ShopApi;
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

    ProductService(
            ProductRepository products,
            CategoryRepository categories,
            ShopApi shops,
            MediaApi media,
            ProductViews views) {
        this.products = products;
        this.categories = categories;
        this.shops = shops;
        this.media = media;
        this.views = views;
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
        Product product = products.lockByIdAndShopId(productId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        CatalogErrorCode.CATALOG_PRODUCT_NOT_FOUND,
                        CatalogErrorCode.CATALOG_PRODUCT_NOT_FOUND.description()));
        requireUsable(caller, details);
        product.replace(details.name(), details.description(), details.categoryId(), details.imageIds());
        return views.of(products.saveAndFlush(product));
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
