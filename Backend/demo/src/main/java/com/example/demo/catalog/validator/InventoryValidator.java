package com.example.demo.catalog.validator;

import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.catalog.exception.InvalidInventoryStateException;
import com.example.demo.catalog.exception.InvalidQuantityException;
import com.example.demo.catalog.util.ProductVariantUtils;
import org.springframework.stereotype.Component;

@Component
public class InventoryValidator {

    public void validateQuantity(ProductVariant variant, long quantity) {
        if (quantity <= 0) {
            throw new InvalidQuantityException("Quantity must be greater than zero");
        }
        if (quantity > ProductVariantUtils.getAvailableStock(variant)) {
            throw new InsufficientStockException("Quantity exceeds available stock");
        }
    }

    public void validateQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new InvalidQuantityException("Quantity must be greater than zero");
        }
    }

    public void validateInventory(Inventory inventory) {
        if (inventory == null) {
            throw new InvalidInventoryStateException("Inventory not found for product variant");
        }
    }

    public void validateReservedQuantity(int reservedQuantity) {
        if (reservedQuantity < 0) {
            throw new InvalidInventoryStateException("Reserved quantity cannot be negative");
        }
    }

    public void validateStockReduction(Inventory inventory, Integer quantity) {
        validateQuantity(quantity);
        validateInventory(inventory);
        int reservedQuantity =
            inventory.getReservedQuantity() == null ? 0 : inventory.getReservedQuantity();
        if (quantity > reservedQuantity) {
            throw new InsufficientStockException("Quantity exceeds reserved stock");
        }
        int onHandQuantity =
            inventory.getOnHandQuantity() == null ? 0 : inventory.getOnHandQuantity();
        if (quantity > onHandQuantity) {
            throw new InsufficientStockException("Quantity exceeds on-hand stock");
        }
    }
}
