package com.example.demo.catalog.validator;

import static com.example.demo.testdata.catalog.ProductTestData.fullyReservedVariant;
import static com.example.demo.testdata.catalog.ProductTestData.inStockVariant;
import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.catalog.exception.InvalidInventoryStateException;
import com.example.demo.catalog.exception.InvalidQuantityException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class InventoryValidatorTest {

    private final InventoryValidator validator = new InventoryValidator();

    @ParameterizedTest(name = "quantity={0} must be present and positive")
    @NullSource
    @ValueSource(ints = { 0, -1 })
    void validateQuantity_shouldRejectQuantity_whenNullOrNonPositive(Integer quantity) {
        assertThrows(InvalidQuantityException.class, () -> validator.validateQuantity(quantity));
    }

    @ParameterizedTest(name = "quantity={0}, available=8 → accepted")
    @ValueSource(longs = { 1L, 8L })
    void validateQuantity_shouldAcceptPositiveQuantityWithinAvailableStock(long quantity) {
        assertDoesNotThrow(() -> validator.validateQuantity(variant(), quantity));
    }

    @Test
    void validateQuantity_shouldRejectQuantity_whenItExceedsAvailableStock() {
        assertThrows(InsufficientStockException.class, () ->
            validator.validateQuantity(variant(), 9L)
        );
    }

    @Test
    void validateQuantity_shouldRejectQuantity_whenItIsZero() {
        assertThrows(InvalidQuantityException.class, () ->
            validator.validateQuantity(variant(), 0L)
        );
    }

    @Test
    void validateInventory_shouldRejectMissingInventory() {
        assertThrows(InvalidInventoryStateException.class, () -> validator.validateInventory(null));
    }

    @Test
    void validateInventory_shouldAcceptExistingInventory() {
        assertDoesNotThrow(() -> validator.validateInventory(inStockVariant().getInventory()));
    }

    @Test
    void validateReservedQuantity_shouldAcceptZero() {
        assertDoesNotThrow(() -> validator.validateReservedQuantity(0));
    }

    @Test
    void validateReservedQuantity_shouldRejectNegativeReservation() {
        assertThrows(InvalidInventoryStateException.class, () ->
            validator.validateReservedQuantity(-1)
        );
    }

    @ParameterizedTest(name = "onHand=10, reserved=10, quantity={0} → accepted")
    @ValueSource(ints = { 1, 9, 10 })
    void validateStockReduction_shouldAllowConsumption_whenQuantityIsWithinReservedAndOnHandStock(
        int quantity
    ) {
        Inventory inventory = fullyReservedVariant().getInventory();

        assertDoesNotThrow(() -> validator.validateStockReduction(inventory, quantity));
    }

    @ParameterizedTest(
        name = "onHand={0}, reserved={1}, quantity={2} → insufficient reserved stock"
    )
    @CsvSource(value = { "10, 2, 3", "10, 0, 1", "10, NULL, 1" }, nullValues = "NULL")
    void validateStockReduction_shouldRejectQuantity_whenItExceedsReservedStock(
        Integer onHand,
        Integer reserved,
        int quantity
    ) {
        Inventory inventory = new Inventory();
        inventory.setOnHandQuantity(onHand);
        inventory.setReservedQuantity(reserved);

        InsufficientStockException exception = assertThrows(InsufficientStockException.class, () ->
            validator.validateStockReduction(inventory, quantity)
        );

        assertThat(exception).hasMessage("Quantity exceeds reserved stock");
    }

    @ParameterizedTest(name = "onHand={0}, reserved={1}, quantity={2} → insufficient on-hand stock")
    @CsvSource(value = { "10, 12, 11", "NULL, 2, 1" }, nullValues = "NULL")
    void validateStockReduction_shouldRejectInsufficientOnHandStock(
        Integer onHand,
        int reserved,
        int quantity
    ) {
        Inventory inventory = new Inventory();
        inventory.setOnHandQuantity(onHand);
        inventory.setReservedQuantity(reserved);

        InsufficientStockException exception = assertThrows(InsufficientStockException.class, () ->
            validator.validateStockReduction(inventory, quantity)
        );

        assertThat(exception).hasMessage("Quantity exceeds on-hand stock");
    }

    @ParameterizedTest(name = "quantity={0} → invalid quantity")
    @NullSource
    @ValueSource(ints = { 0, -1 })
    void validateStockReduction_shouldRejectQuantity_whenNullOrNonPositive(Integer quantity) {
        Inventory inventory = fullyReservedVariant().getInventory();

        assertThrows(InvalidQuantityException.class, () ->
            validator.validateStockReduction(inventory, quantity)
        );
    }

    @Test
    void validateStockReduction_shouldRejectMissingInventory() {
        assertThrows(InvalidInventoryStateException.class, () ->
            validator.validateStockReduction(null, 1)
        );
    }
}
