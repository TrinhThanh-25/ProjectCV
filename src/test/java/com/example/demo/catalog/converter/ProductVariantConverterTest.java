package com.example.demo.catalog.converter;

import static com.example.demo.testdata.catalog.ProductTestData.freeVariant;
import static com.example.demo.testdata.catalog.ProductTestData.inStockVariant;
import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProductVariantConverterTest {

    private final ProductVariantConverter converter = new ProductVariantConverter();

    @Test
    void toResponse_shouldMapAllFieldsAndCalculateAvailableStock() {
        ProductVariant variant = inStockVariant();
        variant.setSku("SKU");
        variant.setWeight(new BigDecimal("1.25"));

        ProductVariantResponse result = converter.toResponse(variant);

        assertThat(result)
            .usingRecursiveComparison()
            .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
            .isEqualTo(
                ProductVariantResponse.builder()
                    .id(4L)
                    .sku("SKU")
                    .optionCombination("Blue / M")
                    .sellingPrice(new BigDecimal("100"))
                    .weight(new BigDecimal("1.25"))
                    .imageUrl("https://example.com/item.png")
                    .productId(3L)
                    .availableStock(8)
                    .purchasable(true)
                    .build()
            );
    }

    @ParameterizedTest(name = "invalid price={0}")
    @NullSource
    @ValueSource(strings = { "-1", "-0.01" })
    void toResponse_shouldRejectPurchase_whenPriceIsMissingOrNegative(BigDecimal price) {
        ProductVariant variant = variant();
        variant.setSellingPrice(price);

        ProductVariantResponse result = converter.toResponse(variant);

        assertThat(result.getSellingPrice()).isEqualTo(price);
        assertThat(result.getPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldAllowZeroPrice_whenStockAndStatusesAreValid() {
        assertThat(converter.toResponse(freeVariant()).getPurchasable()).isTrue();
    }

    @ParameterizedTest(name = "onHand={0}, reserved={1}, available={2}, purchasable={3}")
    @CsvSource(
        value = {
            "10,10,0,false",
            "10,11,0,false",
            "10,9,1,true",
            "10,NULL,10,true",
            "NULL,2,0,false",
        },
        nullValues = "NULL"
    )
    void toResponse_shouldReflectStockAfterReservations(
        Integer onHand,
        Integer reserved,
        int expectedStock,
        boolean purchasable
    ) {
        ProductVariant variant = variant();
        variant.getInventory().setOnHandQuantity(onHand);
        variant.getInventory().setReservedQuantity(reserved);

        ProductVariantResponse result = converter.toResponse(variant);

        assertThat(result.getAvailableStock()).isEqualTo(expectedStock);
        assertThat(result.getPurchasable()).isEqualTo(purchasable);
    }

    @Test
    void toResponse_shouldDefaultStockToZeroAndRejectPurchase_whenInventoryIsMissing() {
        ProductVariant variant = variant();
        variant.setInventory(null);

        ProductVariantResponse result = converter.toResponse(variant);

        assertThat(result.getAvailableStock()).isZero();
        assertThat(result.getPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldOmitProductIdAndRejectPurchase_whenProductIsMissing() {
        ProductVariant variant = variant();
        variant.setProduct(null);

        ProductVariantResponse result = converter.toResponse(variant);

        assertThat(result.getProductId()).isNull();
        assertThat(result.getPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldRejectPurchase_whenShopIsMissing() {
        ProductVariant variant = variant();
        variant.getProduct().setShop(null);

        assertThat(converter.toResponse(variant).getPurchasable()).isFalse();
    }

    @ParameterizedTest(name = "product status={0}")
    @NullSource
    @EnumSource(value = ProductStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "ACTIVE")
    void toResponse_shouldRejectPurchase_whenProductIsNotActive(ProductStatus status) {
        ProductVariant variant = variant();
        variant.getProduct().setProductStatus(status);

        assertThat(converter.toResponse(variant).getPurchasable()).isFalse();
    }

    @ParameterizedTest(name = "shop status={0}")
    @NullSource
    @EnumSource(value = ShopStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "ACTIVE")
    void toResponse_shouldRejectPurchase_whenShopIsNotActive(ShopStatus status) {
        ProductVariant variant = variant();
        variant.getProduct().getShop().setShopStatus(status);

        assertThat(converter.toResponse(variant).getPurchasable()).isFalse();
    }

    @Test
    void toResponseList_shouldMapDistinctVariantsInInputOrder() {
        ProductVariant first = variant();
        first.setId(9L);
        first.setSku("FIRST");
        ProductVariant second = variant();
        second.setId(2L);
        second.setSku("SECOND");
        second.setSellingPrice(BigDecimal.ZERO);
        second.setProduct(null);

        List<ProductVariantResponse> result = converter.toResponseList(List.of(first, second));

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    ProductVariantResponse.builder()
                        .id(9L)
                        .sku("FIRST")
                        .optionCombination("Blue / M")
                        .sellingPrice(new BigDecimal("100.00"))
                        .imageUrl("https://example.com/item.png")
                        .productId(3L)
                        .availableStock(8)
                        .purchasable(true)
                        .build(),
                    ProductVariantResponse.builder()
                        .id(2L)
                        .sku("SECOND")
                        .optionCombination("Blue / M")
                        .sellingPrice(BigDecimal.ZERO)
                        .imageUrl("https://example.com/item.png")
                        .availableStock(8)
                        .purchasable(false)
                        .build()
                )
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }
}
