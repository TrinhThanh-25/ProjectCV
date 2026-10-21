package com.example.demo.catalog.service;

import com.example.demo.catalog.converter.ProductVariantConverter;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.catalog.util.ProductVariantUtils;
import com.example.demo.catalog.validator.InventoryValidator;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductVariantServiceImpl implements ProductVariantService {

    private final InventoryValidator inventoryValidator;
    private final ProductVariantRepository productVariantRepository;
    private final ProductVariantConverter productVariantConverter;

    public ProductVariantServiceImpl(
        ProductVariantRepository productVariantRepository,
        ProductVariantConverter productVariantConverter,
        InventoryValidator inventoryValidator
    ) {
        this.inventoryValidator = inventoryValidator;
        this.productVariantRepository = productVariantRepository;
        this.productVariantConverter = productVariantConverter;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductVariant getProductVariantEntity(Long variantId) {
        return productVariantRepository
            .findByIdAndProductProductStatusAndProductShopShopStatus(
                variantId,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
            .orElseThrow(() -> new ResourceNotFoundException("Product variant not found"));
    }

    @Override
    public void validateQuantity(ProductVariant variant, Integer quantity) {
        validateQuantity(variant, quantity == null ? 0L : quantity.longValue());
    }

    @Override
    public void validateQuantity(ProductVariant variant, long quantity) {
        inventoryValidator.validateQuantity(variant, quantity);
    }

    @Override
    public int getAvailableStock(ProductVariant variant) {
        return ProductVariantUtils.getAvailableStock(variant);
    }

    @Override
    @Transactional
    public void reserveStock(Long variantId, Integer quantity) {
        ProductVariant variant = getProductVariantEntity(variantId);
        validateQuantity(variant, quantity);
        Inventory inventory = variant.getInventory();
        inventoryValidator.validateInventory(inventory);
        inventory.setReservedQuantity(inventory.getReservedQuantity() + quantity);
    }

    @Override
    @Transactional
    public void reduceStock(Long variantId, Integer quantity) {
        ProductVariant variant = getProductVariantEntity(variantId);
        Inventory inventory = variant.getInventory();
        inventoryValidator.validateStockReduction(inventory, quantity);
        inventory.setReservedQuantity(inventory.getReservedQuantity() - quantity);
        inventory.setOnHandQuantity(inventory.getOnHandQuantity() - quantity);
    }

    @Override
    @Transactional
    public void releaseReservedStock(Long variantId, Integer quantity) {
        inventoryValidator.validateQuantity(quantity);
        ProductVariant variant = getProductVariantEntity(variantId);
        Inventory inventory = variant.getInventory();
        inventoryValidator.validateInventory(inventory);
        int reservedQuantity = inventory.getReservedQuantity() - quantity;
        inventoryValidator.validateReservedQuantity(reservedQuantity);
        inventory.setReservedQuantity(reservedQuantity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariant> getProductVariantsEntity(Long productId) {
        return productVariantRepository.findByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariantResponse> getProductVariants(Long productId) {
        return productVariantConverter.toResponseList(getProductVariantsEntity(productId));
    }
}
