package com.example.demo.cart.converter;

import static com.example.demo.testdata.cart.CartTestData.cartItem;
import static com.example.demo.testdata.cart.CartTestData.emptyCart;
import static com.example.demo.testdata.catalog.ProductTestData.fullyReservedVariant;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CartItemConverterTest {

    private final CartItemConverter converter = new CartItemConverter();

    @Test
    void toEntity_shouldCopyQuantityAndSelectNewItem() {
        CartItemRequest request = new CartItemRequest();
        request.setQuantity(3);
        request.setProductVariantId(4L);

        CartItem result = converter.toEntity(request);

        assertThat(result.getQuantity()).isEqualTo(3);
        assertThat(result.getIsSelected()).isTrue();
        assertThat(result.getProductVariant()).isNull();
        assertThat(result.getCart()).isNull();
    }

    @Test
    void toResponse_shouldReturnSoldOutUnpurchasableItem_whenVariantIsMissing() {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.setProductVariant(null);

        CartItemResponse result = converter.toResponse(item);

        assertThat(result.getAvailableStock()).isZero();
        assertThat(result.getIsSoldOut()).isTrue();
        assertThat(result.getIsPurchasable()).isFalse();
        assertThat(result.getProductVariantId()).isNull();
        assertThat(result.getTotalPrice()).isNull();
        assertThat(result.getQuantity()).isEqualTo(2);
    }

    @ParameterizedTest(name = "invalid price={0}")
    @NullSource
    @ValueSource(strings = { "-1", "-0.01" })
    void toResponse_shouldOmitLineTotalAndRejectPurchase_whenPriceIsInvalid(BigDecimal price) {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.getProductVariant().setSellingPrice(price);

        CartItemResponse result = converter.toResponse(item);

        assertThat(result.getUnitPrice()).isEqualTo(price);
        assertThat(result.getTotalPrice()).isNull();
        assertThat(result.getIsPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldAllowZeroPrice_whenStockAndQuantityAreValid() {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.getProductVariant().setSellingPrice(BigDecimal.ZERO);

        CartItemResponse result = converter.toResponse(item);

        assertThat(result.getTotalPrice()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getIsPurchasable()).isTrue();
    }

    @ParameterizedTest(name = "invalid quantity={0}")
    @NullSource
    @ValueSource(ints = { 0, -1 })
    void toResponse_shouldOmitLineTotalAndRejectPurchase_whenQuantityIsInvalid(Integer quantity) {
        CartItemResponse result = converter.toResponse(cartItem(1L, shop(), quantity, true));

        assertThat(result.getQuantity()).isEqualTo(quantity);
        assertThat(result.getTotalPrice()).isNull();
        assertThat(result.getIsPurchasable()).isFalse();
    }

    @ParameterizedTest(name = "quantity={0}, purchasable={1}, total={2}")
    @CsvSource({ "8,true,800", "9,false,900" })
    void toResponse_shouldCompareQuantityWithAvailableStock(
        int quantity,
        boolean purchasable,
        BigDecimal total
    ) {
        CartItemResponse result = converter.toResponse(cartItem(1L, shop(), quantity, true));

        assertThat(result.getIsPurchasable()).isEqualTo(purchasable);
        assertThat(result.getIsSoldOut()).isFalse();
        assertThat(result.getTotalPrice()).isEqualByComparingTo(total);
    }

    @Test
    void toResponse_shouldMarkItemSoldOut_whenAvailableStockIsZero() {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.setProductVariant(fullyReservedVariant());

        CartItemResponse result = converter.toResponse(item);

        assertThat(result.getAvailableStock()).isZero();
        assertThat(result.getIsSoldOut()).isTrue();
        assertThat(result.getIsPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldDefaultStockToZero_whenInventoryIsMissing() {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.getProductVariant().setInventory(null);

        CartItemResponse result = converter.toResponse(item);

        assertThat(result.getAvailableStock()).isZero();
        assertThat(result.getIsSoldOut()).isTrue();
        assertThat(result.getIsPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldRejectPurchaseAndOmitProductFields_whenProductIsMissing() {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.getProductVariant().setProduct(null);

        CartItemResponse result = converter.toResponse(item);

        assertThat(result.getProductId()).isNull();
        assertThat(result.getShopId()).isNull();
        assertThat(result.getIsPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldRejectPurchaseAndOmitShopFields_whenShopIsMissing() {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.getProductVariant().getProduct().setShop(null);

        CartItemResponse result = converter.toResponse(item);

        assertThat(result.getProductId()).isEqualTo(3L);
        assertThat(result.getShopId()).isNull();
        assertThat(result.getIsPurchasable()).isFalse();
    }

    @ParameterizedTest(name = "product status={0}")
    @NullSource
    @EnumSource(value = ProductStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "ACTIVE")
    void toResponse_shouldRejectPurchase_whenProductIsNotActive(ProductStatus status) {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.getProductVariant().getProduct().setProductStatus(status);

        assertThat(converter.toResponse(item).getIsPurchasable()).isFalse();
    }

    @ParameterizedTest(name = "shop status={0}")
    @NullSource
    @EnumSource(value = ShopStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "ACTIVE")
    void toResponse_shouldRejectPurchase_whenShopIsNotActive(ShopStatus status) {
        CartItem item = cartItem(1L, shop(), 2, true);
        item.getProductVariant().getProduct().getShop().setShopStatus(status);

        assertThat(converter.toResponse(item).getIsPurchasable()).isFalse();
    }

    @Test
    void toResponse_shouldTreatMissingSelectionAsUnselected() {
        assertThat(converter.toResponse(cartItem(1L, shop(), 2, null)).getIsSelected()).isFalse();
    }

    @Test
    void toResponseList_shouldPreserveItemOrder() {
        List<CartItemResponse> result = converter.toResponseList(
            List.of(cartItem(3L, shop(), 2, true), cartItem(1L, shop(), 3, false))
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    CartItemResponse.builder()
                        .id(3L)
                        .quantity(2)
                        .isSelected(true)
                        .productVariantId(4L)
                        .productVariantName("Blue / M")
                        .productId(3L)
                        .productName("Demo product")
                        .shopId(2L)
                        .shopName("Demo shop")
                        .productStatus(ProductStatus.ACTIVE)
                        .shopStatus(ShopStatus.ACTIVE)
                        .unitPrice(new BigDecimal("100.00"))
                        .totalPrice(new BigDecimal("200.00"))
                        .availableStock(8)
                        .isSoldOut(false)
                        .isPurchasable(true)
                        .build(),
                    CartItemResponse.builder()
                        .id(1L)
                        .quantity(3)
                        .isSelected(false)
                        .productVariantId(4L)
                        .productVariantName("Blue / M")
                        .productId(3L)
                        .productName("Demo product")
                        .shopId(2L)
                        .shopName("Demo shop")
                        .productStatus(ProductStatus.ACTIVE)
                        .shopStatus(ShopStatus.ACTIVE)
                        .unitPrice(new BigDecimal("100.00"))
                        .totalPrice(new BigDecimal("300.00"))
                        .availableStock(8)
                        .isSoldOut(false)
                        .isPurchasable(true)
                        .build()
                )
            );
    }

    @Test
    void toResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(converter.toResponseList(List.of())).isEmpty();
    }

    @Test
    void updateEntity_shouldUpdateQuantityAndPreserveOtherFields() {
        CartItem item = cartItem(1L, shop(), 2, false);
        ProductVariant variant = item.getProductVariant();
        Cart cart = emptyCart();
        LocalDateTime addedAt = LocalDateTime.of(2025, 1, 1, 12, 0);
        item.setCart(cart);
        item.setAddedAt(addedAt);
        CartItemRequest request = new CartItemRequest();
        request.setQuantity(4);
        request.setProductVariantId(99L);

        converter.updateEntity(request, item);

        assertThat(item.getQuantity()).isEqualTo(4);
        assertThat(item.getId()).isEqualTo(1L);
        assertThat(item.getIsSelected()).isFalse();
        assertThat(item.getProductVariant()).isSameAs(variant);
        assertThat(item.getCart()).isSameAs(cart);
        assertThat(item.getAddedAt()).isEqualTo(addedAt);
    }
}
