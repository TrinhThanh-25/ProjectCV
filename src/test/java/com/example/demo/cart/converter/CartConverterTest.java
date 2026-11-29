package com.example.demo.cart.converter;

import static com.example.demo.testdata.cart.CartTestData.cart;
import static com.example.demo.testdata.cart.CartTestData.cartItem;
import static com.example.demo.testdata.cart.CartTestData.cartWithPlatformVoucher;
import static com.example.demo.testdata.catalog.ProductTestData.fullyReservedVariant;
import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.userPlatformVoucher;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.dto.response.CartShopResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.enums.DiscountType;
import com.example.demo.shop.entity.Shop;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartConverterTest {

    @Mock
    private CartShopConverter cartShopConverter;

    @Mock
    private UserPlatformVoucherConverter userPlatformVoucherConverter;

    @Mock
    private PlatformVoucherConverter platformVoucherConverter;

    @InjectMocks
    private CartConverter converter;

    @ParameterizedTest(name = "items={0}")
    @NullAndEmptySource
    void toResponse_shouldReturnZeroTotals_whenCartItemsAreMissingOrEmpty(List<CartItem> items) {
        CartResponse result = converter.toResponse(cart(items), null, Map.of(), 0L);

        assertThat(result.getId()).isEqualTo(11L);
        assertThat(result.getShops()).isEmpty();
        assertThat(result.getMerchandiseTotal()).isEqualByComparingTo("0");
        assertThat(result.getShopDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getPlatformDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("0");
        assertThat(result.getSelectedCount()).isZero();
        assertThat(result.getTotalQuantity()).isZero();

        verifyNoInteractions(
            cartShopConverter,
            userPlatformVoucherConverter,
            platformVoucherConverter
        );
    }

    @Test
    void toResponse_shouldGroupAllItemsByShopAndPreserveFirstAppearanceOrder() {
        TwoShopCartFixture fixture = twoShopCart(3);
        Shop first = fixture.firstShop();
        Shop second = fixture.secondShop();
        CartItem a = fixture.firstItem();
        CartItem b = fixture.secondItem();
        CartItem c = cartItem(3L, first, 1, false);
        c.setCart(fixture.cart());
        fixture.cart().getCartItems().add(c);
        CartShopResponse firstResponse = shopResponse("200", "20", List.of());
        CartShopResponse secondResponse = shopResponse("300", "30", List.of());
        when(cartShopConverter.toResponse(first, List.of(a, c), null, 0L)).thenReturn(
            firstResponse
        );
        when(cartShopConverter.toResponse(second, List.of(b), null, 0L)).thenReturn(secondResponse);

        CartResponse result = converter.toResponse(fixture.cart(), null, Map.of(), 0L);

        assertThat(result.getShops()).containsExactly(firstResponse, secondResponse);
        assertThat(result.getMerchandiseTotal()).isEqualByComparingTo("500");
        assertThat(result.getShopDiscountTotal()).isEqualByComparingTo("50");
        assertThat(result.getDiscountTotal()).isEqualByComparingTo("50");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("450");
        assertThat(result.getPlatformVoucher()).isNull();
        assertThat(result.getPlatformDiscountTotal()).isEqualByComparingTo("0");

        verifyNoInteractions(userPlatformVoucherConverter, platformVoucherConverter);
    }

    @ParameterizedTest(name = "usage count={0}")
    @ValueSource(longs = { 0L, 3L })
    void toResponse_shouldAssignVoucherOnlyToItsShopAndDefaultMissingUsageCount(long usedCount) {
        TwoShopCartFixture fixture = twoShopCart(1);
        Shop first = fixture.firstShop();
        Shop second = fixture.secondShop();
        CartItem a = fixture.firstItem();
        CartItem b = fixture.secondItem();
        Cart cart = fixture.cart();
        ShopVoucher voucher = attachShopVoucher(cart, first);
        CartShopResponse firstResponse = shopResponse("200", "20", List.of());
        firstResponse.setShopId(first.getId());
        CartShopResponse secondResponse = shopResponse("100", "0", List.of());
        secondResponse.setShopId(second.getId());
        when(cartShopConverter.toResponse(first, List.of(a), voucher, usedCount)).thenReturn(
            firstResponse
        );
        when(cartShopConverter.toResponse(second, List.of(b), null, 0L)).thenReturn(secondResponse);
        Map<Long, Long> usage = usedCount == 0L ? Map.of() : Map.of(voucher.getId(), usedCount);

        CartResponse result = converter.toResponse(cart, null, usage, 0L);

        assertThat(result.getShops()).containsExactly(firstResponse, secondResponse);
        assertThat(result.getTotalPrice()).isEqualByComparingTo("280");
    }

    @Test
    void toResponse_shouldShowUnavailableVoucherWithZeroQuantity_whenAllocationIsMissing() {
        Cart cart = cart(List.of());
        PlatformVoucher voucher = platformVoucher();
        cart.setPlatformVoucher(voucher);
        PlatformVoucherSummaryResponse summary = PlatformVoucherSummaryResponse.builder()
            .id(voucher.getId())
            .title(voucher.getTitle())
            .available(true)
            .quantity(5)
            .build();
        when(platformVoucherConverter.toSummaryResponse(voucher, 3L)).thenReturn(summary);

        CartResponse result = converter.toResponse(cart, null, Map.of(), 3L);

        assertThat(result.getPlatformVoucher().getId()).isEqualTo(voucher.getId());
        assertThat(result.getPlatformVoucher().getTitle()).isEqualTo(voucher.getTitle());
        assertThat(result.getPlatformVoucher().getQuantity()).isZero();
        assertThat(result.getPlatformVoucher().getAvailable()).isFalse();
        assertThat(result.getPlatformVoucher()).isNotSameAs(summary);
        assertThat(summary.getAvailable()).isTrue();
        assertThat(summary.getQuantity()).isEqualTo(5);
        assertThat(result.getPlatformDiscountTotal()).isEqualByComparingTo("0");

        verifyNoInteractions(userPlatformVoucherConverter);
    }

    @ParameterizedTest(name = "type={0}, value={1}, cap={2}, expected={3}")
    @CsvSource(
        value = {
            "PERCENTAGE,10,NULL,8",
            "PERCENTAGE,10,3,3",
            "FIXED_AMOUNT,500,NULL,80",
            "FIXED_AMOUNT,5,NULL,5",
            "PERCENTAGE,10,0,0",
        },
        nullValues = "NULL"
    )
    void toResponse_shouldApplyPlatformDiscountAfterShopDiscountWithinLimits(
        DiscountType type,
        BigDecimal value,
        BigDecimal cap,
        BigDecimal expected
    ) {
        Cart cart = cartWithPlatformVoucher(1);
        PlatformVoucher voucher = cart.getPlatformVoucher();
        voucher.setDiscountType(type);
        voucher.setDiscountValue(value);
        voucher.setMaximumDiscount(cap);
        voucher.setMinimumSpend(new BigDecimal("80"));
        UserPlatformVoucher allocation = userPlatformVoucher(voucher, 2);
        givenSingleShopTotals(cart, "100", "20");
        when(userPlatformVoucherConverter.toSummaryResponse(allocation, 3L)).thenReturn(
            PlatformVoucherSummaryResponse.builder().available(true).quantity(2).build()
        );

        CartResponse result = converter.toResponse(cart, allocation, Map.of(), 3L);

        assertThat(result.getPlatformVoucher().getAvailable()).isTrue();
        assertThat(result.getPlatformDiscountTotal()).isEqualByComparingTo(expected);
        assertThat(result.getDiscountTotal()).isEqualByComparingTo(
            new BigDecimal("20").add(expected)
        );
        assertThat(result.getTotalPrice()).isEqualByComparingTo(
            new BigDecimal("80").subtract(expected)
        );
        assertThat(allocation.getQuantity()).isEqualTo(2);
    }

    @ParameterizedTest(name = "available={0}")
    @NullSource
    @ValueSource(booleans = false)
    void toResponse_shouldOmitPlatformDiscount_whenVoucherIsUnavailable(Boolean available) {
        Cart cart = cartWithPlatformVoucher(1);
        UserPlatformVoucher allocation = userPlatformVoucher(cart.getPlatformVoucher(), 2);
        givenSingleShopTotals(cart, "100", "20");
        when(userPlatformVoucherConverter.toSummaryResponse(allocation, 0L)).thenReturn(
            PlatformVoucherSummaryResponse.builder().available(available).build()
        );

        CartResponse result = converter.toResponse(cart, allocation, Map.of(), 0L);

        assertThat(result.getPlatformVoucher().getAvailable()).isFalse();
        assertThat(result.getPlatformDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("80");
    }

    @ParameterizedTest(name = "subtotal={0}, shop discount={1}, minimum={2}, total={3}")
    @CsvSource({ "100,20,81,80", "10,20,0,0" })
    void toResponse_shouldRejectPlatformVoucherAndKeepTotalNonNegative_whenEligibleBaseIsInsufficient(
        String subtotal,
        String discount,
        BigDecimal minimum,
        String expectedTotal
    ) {
        Cart cart = cartWithPlatformVoucher(1);
        PlatformVoucher voucher = cart.getPlatformVoucher();
        voucher.setMinimumSpend(minimum);
        UserPlatformVoucher allocation = userPlatformVoucher(voucher, 2);
        givenSingleShopTotals(cart, subtotal, discount);
        when(userPlatformVoucherConverter.toSummaryResponse(allocation, 0L)).thenReturn(
            PlatformVoucherSummaryResponse.builder().available(true).build()
        );

        CartResponse result = converter.toResponse(cart, allocation, Map.of(), 0L);

        assertThat(result.getPlatformVoucher().getAvailable()).isFalse();
        assertThat(result.getPlatformDiscountTotal()).isEqualByComparingTo("0");
        assertThat(result.getTotalPrice()).isEqualByComparingTo(expectedTotal);
    }

    @Test
    void toResponse_shouldCountSelectionsAcrossShopsIncludingUnpurchasableItems() {
        TwoShopCartFixture fixture = twoShopCart(3);
        Shop first = fixture.firstShop();
        Shop second = fixture.secondShop();
        CartItem a = fixture.firstItem();
        CartItem b = fixture.secondItem();
        CartItem c = cartItem(3L, second, 1, false);
        CartItem d = cartItem(4L, second, 1, null);
        c.setCart(fixture.cart());
        d.setCart(fixture.cart());
        fixture.cart().getCartItems().addAll(List.of(c, d));
        ProductVariant unavailableVariant = fullyReservedVariant();
        unavailableVariant.getProduct().setShop(first);
        a.setProductVariant(unavailableVariant);
        when(cartShopConverter.toResponse(first, List.of(a), null, 0L)).thenReturn(
            shopResponse(
                "0",
                "0",
                List.of(
                    CartItemResponse.builder()
                        .isSelected(true)
                        .isPurchasable(false)
                        .quantity(2)
                        .build()
                )
            )
        );
        when(cartShopConverter.toResponse(second, List.of(b, c, d), null, 0L)).thenReturn(
            shopResponse(
                "0",
                "0",
                List.of(
                    CartItemResponse.builder().isSelected(true).quantity(3).build(),
                    CartItemResponse.builder().isSelected(false).quantity(1).build(),
                    CartItemResponse.builder().isSelected(null).quantity(1).build()
                )
            )
        );

        CartResponse result = converter.toResponse(fixture.cart(), null, Map.of(), 0L);

        assertThat(result.getSelectedCount()).isEqualTo(2);
    }

    @Test
    void toResponse_shouldSumAllQuantitiesIgnoringNullAndNegativeValues() {
        Shop shop = shop();
        CartItem item = cartItem(1L, shop, 2, true);
        List<CartItemResponse> responses = List.of(
            CartItemResponse.builder().quantity(2).isSelected(true).build(),
            CartItemResponse.builder().quantity(3).isSelected(false).build(),
            CartItemResponse.builder().quantity(null).build(),
            CartItemResponse.builder().quantity(-1).build()
        );
        when(cartShopConverter.toResponse(shop, List.of(item), null, 0L)).thenReturn(
            shopResponse("0", "0", responses)
        );

        assertThat(
            converter.toResponse(cart(List.of(item)), null, Map.of(), 0L).getTotalQuantity()
        ).isEqualTo(5L);
    }

    @Test
    void toResponse_shouldComposeNestedConvertersAndPreserveCartState() {
        PlatformVoucherConverter platformConverter = new PlatformVoucherConverter();
        CartConverter realConverter = new CartConverter(
            new CartShopConverter(new CartItemConverter(), new ShopVoucherConverter()),
            new UserPlatformVoucherConverter(platformConverter),
            platformConverter
        );
        TwoShopCartFixture fixture = twoShopCartWithVouchers();
        Cart cart = fixture.cart();
        ShopVoucher shopVoucher = cart.getShopVouchers().getFirst().getShopVoucher();
        UserPlatformVoucher allocation = userPlatformVoucher(cart.getPlatformVoucher(), 2);

        CartResponse result = realConverter.toResponse(cart, allocation, Map.of(), 0L);

        assertThat(result.getMerchandiseTotal()).isEqualByComparingTo("300");
        assertThat(result.getShopDiscountTotal()).isEqualByComparingTo("20");
        assertThat(result.getPlatformDiscountTotal()).isEqualByComparingTo("28");
        assertThat(result.getDiscountTotal()).isEqualByComparingTo("48");
        assertThat(result.getTotalPrice()).isEqualByComparingTo("252");
        assertThat(result.getSelectedCount()).isEqualTo(2);
        assertThat(result.getTotalQuantity()).isEqualTo(3L);
        assertThat(result.getShops().getFirst().getShopVoucher().getId()).isEqualTo(
            shopVoucher.getId()
        );
        assertThat(result.getPlatformVoucher().getQuantity()).isEqualTo(2);
        assertThat(allocation.getQuantity()).isEqualTo(2);
        assertThat(cart.getCartItems()).containsExactly(fixture.firstItem(), fixture.secondItem());
        assertThat(fixture.firstItem().getProductVariant().getInventory().getReservedQuantity()).isEqualTo(2);
    }

    private record TwoShopCartFixture(
        Cart cart, Shop firstShop, Shop secondShop, CartItem firstItem, CartItem secondItem
    ) {}

    private TwoShopCartFixture twoShopCart(int secondQuantity) {
        Shop first = shop();
        Shop second = shop();
        second.setId(22L);
        CartItem firstItem = cartItem(1L, first, 2, true);
        CartItem secondItem = cartItem(2L, second, secondQuantity, true);
        Cart cart = cart(new ArrayList<>(List.of(firstItem, secondItem)));
        firstItem.setCart(cart);
        secondItem.setCart(cart);
        return new TwoShopCartFixture(cart, first, second, firstItem, secondItem);
    }

    private TwoShopCartFixture twoShopCartWithVouchers() {
        TwoShopCartFixture fixture = twoShopCart(1);
        attachShopVoucher(fixture.cart(), fixture.firstShop());
        fixture.cart().setPlatformVoucher(platformVoucher());
        return fixture;
    }

    private ShopVoucher attachShopVoucher(Cart cart, Shop shop) {
        ShopVoucher voucher = shopVoucher();
        voucher.setShop(shop);
        CartShopVoucher selection = new CartShopVoucher();
        selection.setCart(cart);
        selection.setShopVoucher(voucher);
        cart.setShopVouchers(List.of(selection));
        return voucher;
    }

    private void givenSingleShopTotals(Cart cart, String subtotal, String discount) {
        Shop shop = cart.getCartItems().getFirst().getProductVariant().getProduct().getShop();
        when(cartShopConverter.toResponse(shop, cart.getCartItems(), null, 0L)).thenReturn(
            shopResponse(subtotal, discount, List.of())
        );
    }

    private CartShopResponse shopResponse(
        String subtotal,
        String discount,
        List<CartItemResponse> items
    ) {
        return CartShopResponse.builder()
            .items(items)
            .subtotal(new BigDecimal(subtotal))
            .discountTotal(new BigDecimal(discount))
            .totalPrice(new BigDecimal(subtotal).subtract(new BigDecimal(discount)))
            .build();
    }
}
