package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProductVariantConverter {

    public ProductVariantResponse toResponse(ProductVariant productVariant) {
        ProductVariantResponse productVariantResponse = new ProductVariantResponse();
        productVariantResponse.setId(productVariant.getId());
        productVariantResponse.setSku(productVariant.getSku());
        productVariantResponse.setOptionCombination(productVariant.getOptionCombination());
        productVariantResponse.setSellingPrice(productVariant.getSellingPrice());
        productVariantResponse.setWeight(productVariant.getWeight());
        productVariantResponse.setImageUrl(productVariant.getImageUrl());
        productVariantResponse.setProductId(
            productVariant.getProduct() == null ? null : productVariant.getProduct().getId()
        );
        int availableStock = calculateAvailableStock(productVariant.getInventory());
        productVariantResponse.setAvailableStock(availableStock);
        productVariantResponse.setPurchasable(
                productVariant.getProduct() != null
                        && productVariant.getProduct().getProductStatus() == ProductStatus.ACTIVE
                        && productVariant.getProduct().getShop() != null
                        && productVariant.getProduct().getShop().getShopStatus() == ShopStatus.ACTIVE
                        && availableStock > 0
        );
        return productVariantResponse;
    }

    public List<ProductVariantResponse> toResponseList(List<ProductVariant> productVariants) {
        return productVariants.stream().map(this::toResponse).toList();
    }

    private int calculateAvailableStock(Inventory inventory) {
        if (inventory == null || inventory.getOnHandQuantity() == null) {
            return 0;
        }
        int reservedQuantity = inventory.getReservedQuantity() == null
                ? 0
                : inventory.getReservedQuantity();
        return Math.max(inventory.getOnHandQuantity() - reservedQuantity, 0);
    }

}
