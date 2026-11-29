package com.example.demo.catalog.service.impl;

import com.example.demo.catalog.converter.ProductVariantConverter;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.catalog.util.ProductVariantUtils;
import com.example.demo.catalog.validator.InventoryValidator;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.shop.enums.ShopStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductVariantServiceImpl implements ProductVariantService {

    @PersistenceContext
    private EntityManager entityManager;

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
        lockInventory(variant);
        validateQuantity(variant, quantity);
        Inventory inventory = variant.getInventory();
        inventoryValidator.validateInventory(inventory);
        inventory.setReservedQuantity(inventory.getReservedQuantity() + quantity);
    }

    @Override
    @Transactional
    public void reduceStock(Long variantId, Integer quantity) {
        // Fulfill an existing reservation even if the product/shop no longer accepts new sales.
        ProductVariant variant = productVariantRepository.findById(variantId)
            .orElseThrow(() -> new ResourceNotFoundException("Product variant not found"));
        lockInventory(variant);
        Inventory inventory = variant.getInventory();
        inventoryValidator.validateStockReduction(inventory, quantity);
        inventory.setReservedQuantity(inventory.getReservedQuantity() - quantity);
        inventory.setOnHandQuantity(inventory.getOnHandQuantity() - quantity);
    }

    @Override
    @Transactional
    public void lockStock(List<Long> variantIds) {
        variantIds.stream()
            .distinct()
            .sorted()
            .forEach(variantId -> lockInventory(getProductVariantEntity(variantId)));
    }

    private void lockInventory(ProductVariant variant) {
        Inventory inventory = productVariantRepository
            .findInventoryForUpdateByProductVariantId(variant.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Inventory not found"));
        // Refresh after the locking query, since Cart/Order may have loaded stale stock.
        // AUTO flush on the inventory query preserves this transaction's earlier reservations.
        entityManager.refresh(inventory);
        variant.setInventory(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariant> getProductVariantEntities(Long productId) {
        return getProductVariantEntitiesForProducts(List.of(productId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariantResponse> getProductVariants(Long productId) {
        return productVariantConverter.toResponseList(getProductVariantEntities(productId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariant> getProductVariantEntitiesForProducts(List<Long> productIds) {
        return productIds.isEmpty() ? List.of() : productVariantRepository.findByProductIdIn(productIds);
    }
}
