package com.example.demo.catalog.util;

import static com.example.demo.testdata.catalog.ProductTestData.closedShopVariant;
import static com.example.demo.testdata.catalog.ProductTestData.fullyReservedVariant;
import static com.example.demo.testdata.catalog.ProductTestData.inStockVariant;
import static com.example.demo.testdata.catalog.ProductTestData.inactiveProductVariant;
import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static com.example.demo.testdata.catalog.ProductTestData.inventory;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.catalog.entity.ProductVariant;
import java.math.BigDecimal;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class ProductVariantUtilsTest {

    @ParameterizedTest(name = "onHand={0}, reserved={1} → available={2}")
    @CsvSource({ "10, 2, 8", "10, 10, 0", "10, 20, 0" })
    void getAvailableStock_shouldSubtractReservationsAndNeverReturnNegativeStock(
        int onHand,
        int reserved,
        int expected
    ) {
        ProductVariant variant = variant();
        variant.setInventory(inventory(onHand, reserved));

        assertThat(ProductVariantUtils.getAvailableStock(variant)).isEqualTo(expected);
    }

    @Test
    void getAvailableStock_shouldReturnZero_whenInventoryIsMissing() {
        ProductVariant variant = variant();
        variant.setInventory(null);

        assertThat(ProductVariantUtils.getAvailableStock(variant)).isEqualTo(0);
    }

    @ParameterizedTest(name = "price={0} → valid={1}")
    @CsvSource(value = { "NULL, false", "-1, false", "0, true", "1, true" }, nullValues = "NULL")
    void isValidPrice_shouldRequirePresentNonNegativePrice(BigDecimal price, boolean expected) {
        assertThat(ProductVariantUtils.isValidPrice(price)).isEqualTo(expected);
    }

    @Test
    void isPurchasable_shouldAcceptActiveProductAndShop() {
        assertThat(ProductVariantUtils.isPurchasable(inStockVariant())).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unavailableVariants")
    void isPurchasable_shouldRejectUnavailableProductOrShop(
        String scenario,
        ProductVariant variant
    ) {
        assertThat(ProductVariantUtils.isPurchasable(variant)).isFalse();
    }

    @ParameterizedTest(name = "quantity={0}, available=8 → purchasable={1}")
    @CsvSource(value = { "NULL, false", "0, false", "8, true", "9, false" }, nullValues = "NULL")
    void isPurchasable_shouldRequirePositiveQuantityWithinAvailableStock(
        Integer quantity,
        boolean expected
    ) {
        assertThat(ProductVariantUtils.isPurchasable(variant(), quantity)).isEqualTo(expected);
    }

    @Test
    void isPurchasable_shouldRejectMissingPrice() {
        ProductVariant variant = variant();
        variant.setSellingPrice(null);

        assertThat(ProductVariantUtils.isPurchasable(variant)).isFalse();
    }

    @Test
    void isPurchasable_shouldRejectZeroAvailableStock_whenPriceIsZero() {
        ProductVariant variant = fullyReservedVariant();
        variant.setSellingPrice(BigDecimal.ZERO);

        assertThat(ProductVariantUtils.isPurchasable(variant)).isFalse();
    }

    static Stream<Arguments> unavailableVariants() {
        ProductVariant missingProduct = variant();
        missingProduct.setProduct(null);
        return Stream.of(
            Arguments.of("inactive product", inactiveProductVariant()),
            Arguments.of("closed shop", closedShopVariant()),
            Arguments.of("missing product", missingProduct),
            Arguments.of("missing variant", null)
        );
    }
}
