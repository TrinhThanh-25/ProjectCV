package com.example.demo.catalog.util;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;
import java.math.BigDecimal;

public final class ProductVariantUtils {

    private ProductVariantUtils() {}

    public static int getAvailableStock(ProductVariant variant) {
        return variant.getInventory() == null ? 0 : variant.getInventory().getAvailableQuantity();
    }

    public static boolean isValidPrice(BigDecimal price) {
        return price != null && price.signum() >= 0;
    }

    public static boolean isPurchasable(ProductVariant variant) {
        return (
            variant != null &&
            variant.getProduct() != null &&
            variant.getProduct().getProductStatus() == ProductStatus.ACTIVE &&
            variant.getProduct().getShop() != null &&
            variant.getProduct().getShop().getShopStatus() == ShopStatus.ACTIVE &&
            isValidPrice(variant.getSellingPrice()) &&
            getAvailableStock(variant) > 0
        );
    }

    public static boolean isPurchasable(ProductVariant variant, Integer quantity) {
        return (
            isPurchasable(variant) &&
            quantity != null &&
            quantity > 0 &&
            quantity <= getAvailableStock(variant)
        );
    }
}
