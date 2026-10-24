package com.example.demo.cart.converter;

import static com.example.demo.testdata.cart.CartTestData.selectedCartItem;
import static com.example.demo.testdata.cart.CartTestData.unselectedCartItem;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucher;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.dto.response.CartShopResponse;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.shop.entity.Shop;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartShopConverterTest {

    @Mock
    private CartItemConverter cartItemConverter;

    @Mock
    private ShopVoucherConverter shopVoucherConverter;

    @InjectMocks
    private CartShopConverter converter;

    @Test
    void toResponse_shouldMapShopAndAllItemsButSubtotalOnlyPurchasableSelections() {
        Shop shop = shop();
        List<CartItem> items = List.of(
            selectedCartItem(),
            unselectedCartItem(),
            selectedCartItem()
        );
        List<CartItemResponse> responses = List.of(
            itemResponse(1L, true, true, "200"),
            itemResponse(2L, false, true, "300"),
            itemResponse(3L, true, false, "900")
        );
        when(cartItemConverter.toResponseList(items)).thenReturn(responses);

        CartShopResponse result = converter.toResponse(shop, items, null, 0L);

        assertThat(result.getShopId()).isEqualTo(shop.getId());
        assertThat(result.getShopName()).isEqualTo(shop.getShopName());
        assertThat(result.getShopStatus()).isEqualTo(shop.getShopStatus());
        assertThat(result.getItems()).containsExactlyElementsOf(responses);
        assertThat(result.getSubtotal()).isEqualByComparingTo("200");
        assertThat(result.getDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("200");
        assertThat(result.getShopVoucher()).isNull();
    }

    @Test
    void toResponse_shouldReturnZeroTotals_whenItemsAreEmpty() {
        when(cartItemConverter.toResponseList(List.of())).thenReturn(List.of());

        CartShopResponse result = converter.toResponse(shop(), List.of(), null, 0L);

        assertThat(result.getItems()).isEmpty();
        assertThat(result.getSubtotal()).isEqualByComparingTo("0");
        assertThat(result.getDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("0");
    }

    @ParameterizedTest(name = "selected={0}, purchasable={1}")
    @CsvSource(
        value = { "false,true", "NULL,true", "true,false", "true,NULL" },
        nullValues = "NULL"
    )
    void toResponse_shouldExcludeItemFromSubtotal_whenNotSelectedOrNotPurchasable(
        Boolean selected,
        Boolean purchasable
    ) {
        List<CartItem> items = List.of(selectedCartItem());
        when(cartItemConverter.toResponseList(items)).thenReturn(
            List.of(itemResponse(1L, selected, purchasable, "100"))
        );

        CartShopResponse result = converter.toResponse(shop(), items, null, 0L);

        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getSubtotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("0");
    }

    @ParameterizedTest(name = "subtotal={0}, type={1}, value={2}, cap={3}, discount={4}")
    @CsvSource(
        value = {
            "200,PERCENTAGE,10,NULL,20",
            "200,PERCENTAGE,10,5,5",
            "200,FIXED_AMOUNT,500,NULL,200",
            "200,PERCENTAGE,10,0,0",
            "10.05,PERCENTAGE,10,NULL,1.01",
            "200,FIXED_AMOUNT,5,NULL,5",
        },
        nullValues = "NULL"
    )
    void toResponse_shouldCalculateDiscountWithRoundingCapAndSubtotalLimit_whenVoucherIsEligible(
        BigDecimal subtotal,
        DiscountType type,
        BigDecimal value,
        BigDecimal cap,
        BigDecimal expected
    ) {
        List<CartItem> items = List.of(selectedCartItem());
        when(cartItemConverter.toResponseList(items)).thenReturn(
            List.of(itemResponse(1L, true, true, subtotal.toPlainString()))
        );
        ShopVoucher voucher = shopVoucher();
        voucher.setMinimumSpend(subtotal);
        voucher.setDiscountType(type);
        voucher.setDiscountValue(value);
        voucher.setMaximumDiscount(cap);
        ShopVoucherSummaryResponse summary = ShopVoucherSummaryResponse.builder()
            .id(voucher.getId())
            .title("Selected voucher")
            .available(true)
            .build();
        when(shopVoucherConverter.toSummaryResponse(voucher, 3L)).thenReturn(summary);

        CartShopResponse result = converter.toResponse(shop(), items, voucher, 3L);

        assertThat(result.getShopVoucher()).isSameAs(summary);
        assertThat(result.getShopVoucher().getAvailable()).isTrue();
        assertThat(result.getSubtotal()).isEqualByComparingTo(subtotal);
        assertThat(result.getDiscountTotal()).isEqualByComparingTo(expected);
        assertThat(result.getTotalPrice()).isEqualByComparingTo(subtotal.subtract(expected));
    }

    @ParameterizedTest(name = "subtotal={0}, minimum={1}")
    @CsvSource({ "100,101", "0,0" })
    void toResponse_shouldRejectVoucher_whenSelectedSubtotalIsInsufficient(
        BigDecimal subtotal,
        BigDecimal minimum
    ) {
        List<CartItem> items = List.of(selectedCartItem());
        when(cartItemConverter.toResponseList(items)).thenReturn(
            List.of(itemResponse(1L, true, true, subtotal.toPlainString()))
        );
        ShopVoucher voucher = shopVoucher();
        voucher.setMinimumSpend(minimum);
        when(shopVoucherConverter.toSummaryResponse(voucher, 0L)).thenReturn(
            ShopVoucherSummaryResponse.builder().available(true).build()
        );

        CartShopResponse result = converter.toResponse(shop(), items, voucher, 0L);

        assertThat(result.getShopVoucher().getAvailable()).isFalse();
        assertThat(result.getDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo(subtotal);
    }

    @ParameterizedTest(name = "available={0}")
    @NullSource
    @ValueSource(booleans = false)
    void toResponse_shouldRejectVoucher_whenUnavailable(Boolean available) {
        List<CartItem> items = List.of(selectedCartItem());
        when(cartItemConverter.toResponseList(items)).thenReturn(
            List.of(itemResponse(1L, true, true, "200"))
        );
        ShopVoucher voucher = shopVoucher();
        voucher.setMinimumSpend(BigDecimal.ZERO);
        when(shopVoucherConverter.toSummaryResponse(voucher, 0L)).thenReturn(
            ShopVoucherSummaryResponse.builder().available(available).build()
        );

        CartShopResponse result = converter.toResponse(shop(), items, voucher, 0L);

        assertThat(result.getShopVoucher().getAvailable()).isFalse();
        assertThat(result.getDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("200");
    }

    private CartItemResponse itemResponse(
        Long id,
        Boolean selected,
        Boolean purchasable,
        String total
    ) {
        return CartItemResponse.builder()
            .id(id)
            .isSelected(selected)
            .isPurchasable(purchasable)
            .totalPrice(new BigDecimal(total))
            .build();
    }
}
