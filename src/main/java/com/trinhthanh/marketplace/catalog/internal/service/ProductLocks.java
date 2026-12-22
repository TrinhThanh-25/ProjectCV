package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import com.trinhthanh.marketplace.catalog.internal.repository.ProductRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Finds the caller's Product and locks its row, so every write to the Product runs one at a time. */
@Component
class ProductLocks {

    private final ProductRepository products;
    private final ShopApi shops;

    ProductLocks(ProductRepository products, ShopApi shops) {
        this.products = products;
        this.shops = shops;
    }

    /** For writes. Call inside a transaction. Another Shop's Product is 404, never 403; an archived one is 409. */
    Product lock(UserId caller, UUID productId) {
        return lockAny(caller, productId).requireNotArchived();
    }

    /** Like {@link #lock}, but an archived Product is returned too. */
    Product lockAny(UserId caller, UUID productId) {
        return lockAnyIn(shops.sellerShop(caller).id().value(), productId);
    }

    /** Like {@link #lockAny}, for a caller whose Shop is already looked up. */
    Product lockAnyIn(UUID shopId, UUID productId) {
        return products.lockByIdAndShopId(productId, shopId).orElseThrow(ProductLocks::notFound);
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException(CatalogErrorCode.CATALOG_PRODUCT_NOT_FOUND);
    }
}
