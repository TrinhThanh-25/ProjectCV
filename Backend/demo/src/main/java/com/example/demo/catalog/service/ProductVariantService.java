package com.example.demo.catalog.service;

import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import org.springframework.stereotype.Service;

@Service
public class ProductVariantService {
    private final ProductVariantRepository productVariantRepository;

    public ProductVariantService(ProductVariantRepository productVariantRepository) {
        this.productVariantRepository = productVariantRepository;
    }

    public ProductVariant getPurchasableVariant(Long variantId) {
        return productVariantRepository
                .findByIdAndProductProductStatusAndProductShopShopStatus(
                        variantId,
                        ProductStatus.ACTIVE,
                        ShopStatus.ACTIVE
                )
                .orElseThrow(() -> new ResourceNotFoundException("Product variant not found"));
    }

    public void validateQuantity(ProductVariant variant, Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        if (quantity > getAvailableStock(variant)) {
            throw new IllegalArgumentException("Quantity exceeds available stock");
        }
    }

    public int getAvailableStock(ProductVariant variant) {
        Inventory inventory = variant.getInventory();
        if (inventory == null || inventory.getOnHandQuantity() == null) {
            return 0;
        }
        int reserved = inventory.getReservedQuantity() == null ? 0 : inventory.getReservedQuantity();
        return Math.max(inventory.getOnHandQuantity() - reserved, 0);
    }

    public boolean isPurchasable(ProductVariant variant, Integer quantity) {
        Product product = variant == null ? null : variant.getProduct();
        Shop shop = product == null ? null : product.getShop();
        return variant != null
                && product != null
                && product.getProductStatus() == ProductStatus.ACTIVE
                && shop != null
                && shop.getShopStatus() == ShopStatus.ACTIVE
                && quantity != null
                && quantity > 0
                && quantity <= getAvailableStock(variant);
    }
}
