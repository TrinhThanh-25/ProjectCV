package com.example.demo.cart.service;

import static com.example.demo.testdata.cart.CartTestData.cart;
import static com.example.demo.testdata.cart.CartTestData.cartItemRequest;
import static com.example.demo.testdata.cart.CartTestData.cartWithMixedSelection;
import static com.example.demo.testdata.cart.CartTestData.cartWithSelectedItems;
import static com.example.demo.testdata.cart.CartTestData.cartWithVouchers;
import static com.example.demo.testdata.cart.CartTestData.checkoutRequest;
import static com.example.demo.testdata.cart.CartTestData.emptyCart;
import static com.example.demo.testdata.cart.CartTestData.selectedCartItem;
import static com.example.demo.testdata.catalog.ProductTestData.inStockVariant;
import static com.example.demo.testdata.order.OrderTestData.pendingCheckout;
import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.userPlatformVoucher;
import static com.example.demo.testdata.user.AddressTestData.address;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.anyMap;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.cart.converter.CartConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.exception.NoSelectedCartItemsException;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.cart.service.impl.CartServiceImpl;
import com.example.demo.cart.validator.CartValidator;
import com.example.demo.cart.validator.CartVoucherValidator;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.service.CheckoutService;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.service.PlatformVoucherService;
import com.example.demo.promotion.service.ShopVoucherService;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import com.example.demo.user.entity.Address;
import com.example.demo.user.service.AddressService;
import com.example.demo.user.service.UserService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    EntityManager entityManager;

    @Mock
    CartVoucherValidator cartVoucherValidator;

    @Mock
    CartRepository cartRepository;

    @Mock
    UserService userService;

    @Mock
    CartItemService cartItemService;

    @Mock
    ProductVariantService productVariantService;

    @Mock
    CartConverter cartConverter;

    @Mock
    PlatformVoucherService platformVoucherService;

    @Mock
    ShopVoucherService shopVoucherService;

    @Mock
    UserPlatformVoucherService userPlatformVoucherService;

    @Mock
    AddressService addressService;

    @Mock
    CartShopVoucherService cartShopVoucherService;

    @Mock
    CheckoutService checkoutService;

    private CartServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CartServiceImpl(
            cartVoucherValidator,
            cartRepository,
            userService,
            cartItemService,
            productVariantService,
            cartConverter,
            platformVoucherService,
            shopVoucherService,
            userPlatformVoucherService,
            addressService,
            cartShopVoucherService,
            checkoutService,
            new CartValidator()
        );
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
    }

    @Test
    void getCart_shouldBuildResponseUsingCurrentVoucherUsageAndUserAllocation() {
        Cart cart = givenReadableCart(cartWithVouchers());
        UserPlatformVoucher allocation = userPlatformVoucher(cart.getPlatformVoucher(), 2);
        when(userPlatformVoucherService.getUserPlatformVoucherAllocationEntity(1L, 7L)).thenReturn(
            Optional.of(allocation)
        );
        when(shopVoucherService.getRedemptionCounts(List.of(8L))).thenReturn(Map.of(8L, 3L));
        when(platformVoucherService.getRedemptionCounts(List.of(7L))).thenReturn(Map.of(7L, 4L));
        CartResponse response = CartResponse.builder().id(11L).build();
        when(cartConverter.toResponse(cart, allocation, Map.of(8L, 3L), 4L)).thenReturn(response);

        assertThat(service.getCart(1L)).isSameAs(response);
    }

    @Test
    void getCart_shouldCreateCart_whenUserDoesNotHaveOne() {
        Cart cart = emptyCart();
        when(userService.getUserEntity(1L)).thenReturn(cart.getUser());
        when(userService.getUserEntityForUpdate(1L)).thenReturn(cart.getUser());
        when(cartRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.getCart(1L);

        ArgumentCaptor<Cart> captor = ArgumentCaptor.forClass(Cart.class);

        verify(cartRepository).save(captor.capture());

        assertThat(captor.getValue().getUser()).isSameAs(cart.getUser());
        assertThat(captor.getValue().getCartItems()).isEmpty();
    }

    @Test
    void addCartItem_shouldDelegateVariantAndRequestToItemService() {
        Cart cart = givenLockedCart(emptyCart());
        CartItemRequest request = cartItemRequest();
        when(productVariantService.getProductVariantEntity(4L)).thenReturn(inStockVariant());
        service.addCartItem(1L, request);

        verify(cartItemService).addCartItem(
            eq(cart),
            argThat(v -> v.getId().equals(4L)),
            same(request)
        );
    }

    @Test
    void updateCartItem_shouldUpdateOnlyOwnedItem() {
        Cart cart = givenLockedCart(cartWithSelectedItems());
        CartItem item = cart.getCartItems().getFirst();
        when(cartItemService.getCartItemEntity(1L, 13L)).thenReturn(item);
        var request = new com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest();
        request.setQuantity(2);
        service.updateCartItemQuantity(1L, 13L, request);

        verify(cartItemService).updateQuantity(item, request.getQuantity());
    }

    @Test
    void deleteCartItem_shouldDeleteOwnedItem() {
        Cart cart = givenLockedCart(cartWithSelectedItems());
        CartItem item = cart.getCartItems().getFirst();
        when(cartItemService.getCartItemEntity(1L, 13L)).thenReturn(item);
        service.deleteCartItem(1L, 13L);

        verify(cartItemService).deleteCartItem(item);
    }

    @ParameterizedTest(name = "selected={0}")
    @ValueSource(booleans = { true, false })
    void updateItemSelection_shouldApplyRequestedSelection(boolean selected) {
        Cart cart = givenLockedCart(cartWithSelectedItems());
        CartItem item = cart.getCartItems().getFirst();
        when(cartItemService.getCartItemEntity(1L, 13L)).thenReturn(item);
        SelectionRequest request = new SelectionRequest();
        request.setSelected(selected);
        service.updateItemSelection(1L, 13L, request);

        assertThat(item.getIsSelected()).isEqualTo(selected);
    }

    @ParameterizedTest(name = "selected={0}")
    @ValueSource(booleans = { true, false })
    void updateAllSelections_shouldApplySelectionToEveryItem(boolean selected) {
        Cart cart = givenLockedCart(cartWithMixedSelection());
        SelectionRequest request = new SelectionRequest();
        request.setSelected(selected);
        service.updateAllSelections(1L, request);

        assertThat(cart.getCartItems()).allSatisfy(item ->
            assertThat(item.getIsSelected()).isEqualTo(selected)
        );
    }

    @ParameterizedTest(name = "eligible={0}")
    @ValueSource(booleans = { true, false })
    void applyPlatformVoucher_shouldApplyVoucherOnlyWhenEligible(boolean eligible) {
        Cart cart = givenLockedCart(emptyCart());
        PlatformVoucher voucher = platformVoucher();
        UserPlatformVoucher allocation = userPlatformVoucher(voucher, 2);
        when(userPlatformVoucherService.getUserPlatformVoucherEntity(1L, 7L)).thenReturn(
            allocation
        );
        when(
            cartVoucherValidator.validatePlatformEligibility(
                BigDecimal.TEN,
                voucher,
                allocation,
                0L
            )
        ).thenReturn(eligible);
        when(cartConverter.toResponse(eq(cart), any(), anyMap(), anyLong())).thenReturn(
            CartResponse.builder()
                .merchandiseTotal(BigDecimal.TEN)
                .shopDiscountTotal(BigDecimal.ZERO)
                .build()
        );
        CartPlatformVoucherRequest request = new CartPlatformVoucherRequest();
        request.setPlatformVoucherId(7L);

        service.applyPlatformVoucher(1L, request);

        assertThat(cart.getPlatformVoucher()).isEqualTo(eligible ? voucher : null);
    }

    @Test
    void removePlatformVoucher_shouldClearSelectedVoucher() {
        Cart cart = givenLockedCart(cartWithVouchers());
        service.removePlatformVoucher(1L);

        assertThat(cart.getPlatformVoucher()).isNull();
    }

    @ParameterizedTest(name = "eligible={0}")
    @ValueSource(booleans = { true, false })
    void applyShopVoucher_shouldReplaceShopSelectionOnlyWhenEligible(boolean eligible) {
        Cart cart = givenLockedCart(emptyCart());
        ShopVoucher voucher = shopVoucher();
        when(shopVoucherService.getShopVoucherEntity(2L, 8L)).thenReturn(voucher);
        when(cartConverter.toResponse(eq(cart), any(), anyMap(), anyLong())).thenReturn(
            CartResponse.builder().shops(List.of()).build()
        );
        when(cartVoucherValidator.validateShopEligibility(BigDecimal.ZERO, voucher, 0L)).thenReturn(
            eligible
        );
        CartShopVoucherRequest request = new CartShopVoucherRequest();
        request.setShopVoucherId(8L);

        service.applyShopVoucher(1L, 2L, request);

        verify(cartShopVoucherService, times(eligible ? 1 : 0)).applyShopVoucherToCart(
            cart,
            voucher
        );
        verify(cartShopVoucherService, times(eligible ? 1 : 0)).removeExistingShopVoucherForShop(
            cart,
            2L
        );
    }

    @Test
    void removeShopVoucher_shouldRemoveOnlyRequestedShopSelection() {
        Cart cart = givenLockedCart(cartWithVouchers());
        service.removeShopVoucher(1L, 2L);

        verify(cartShopVoucherService).removeExistingShopVoucherForShop(cart, 2L);
    }

    @Test
    void createCartForUser_shouldReuseExistingCartWithoutSavingDuplicate() {
        Cart cart = givenReadableCart(emptyCart());
        service.createCartForUser(cart.getUser());

        verify(cartRepository, never()).save(any());
    }

    @Test
    void checkout_shouldReserveOrderSnapshotsRemoveSelectedItemsAndClearVouchers() {
        Cart cart = givenLockedCart(cartWithMixedSelection());
        CartItem selected = cart.getCartItems().getFirst();
        CartItem unselected = cart.getCartItems().getLast();
        Checkout checkout = pendingCheckout();
        CheckoutRequest request = checkoutRequest();
        stubCreatedCheckout(cart, request, checkout);

        service.checkout(1L, request);

        verify(productVariantService).reserveStock(
            4L,
            checkout.getOrders().getFirst().getOrderItems().getFirst().getQuantity()
        );
        verify(cartItemService).deleteCartItem(selected);
        verify(cartItemService, never()).deleteCartItem(unselected);
        verify(cartShopVoucherService).removeExistingShopVoucherForShop(cart, 2L);

        assertThat(cart.getPlatformVoucher()).isNull();

        verify(cartRepository).saveAndFlush(cart);
    }

    @Test
    void checkout_shouldKeepSelectedItems_whenStockReservationFails() {
        Cart cart = givenLockedCart(cartWithSelectedItems());
        Checkout checkout = pendingCheckout();
        CheckoutRequest request = checkoutRequest();
        stubCreatedCheckout(cart, request, checkout);
        doThrow(new InsufficientStockException("Stock"))
            .when(productVariantService)
            .reserveStock(eq(4L), anyInt());

        assertThrows(InsufficientStockException.class, () -> service.checkout(1L, request));

        assertThat(cart.getCartItems()).hasSize(1);

        verify(cartItemService, never()).deleteCartItem(any());
        verify(cartRepository, never()).saveAndFlush(any());
        verifyNoInteractions(cartShopVoucherService);
    }

    @Test
    void checkout_shouldKeepCartAndVouchers_whenLaterStockReservationFails() {
        Cart cart = givenLockedCart(cartWithVouchers());
        Checkout checkout = pendingCheckout();
        OrderItem first = checkout.getOrders().getFirst().getOrderItems().getFirst();
        CartItem secondSelectedItem = addCheckoutItem(cart, checkout, 5L, 3);
        CheckoutRequest request = checkoutRequest();
        stubCreatedCheckout(cart, request, checkout);
        doNothing().when(productVariantService).reserveStock(4L, first.getQuantity());
        doThrow(new InsufficientStockException("Stock"))
            .when(productVariantService)
            .reserveStock(5L, 3);

        assertThrows(InsufficientStockException.class, () -> service.checkout(1L, request));

        assertThat(cart.getCartItems()).hasSize(2).contains(secondSelectedItem);
        assertThat(cart.getPlatformVoucher()).isNotNull();
        assertThat(cart.getShopVouchers()).hasSize(1);

        verify(productVariantService).reserveStock(4L, first.getQuantity());
        verify(cartItemService, never()).deleteCartItem(any());
        verify(cartRepository, never()).saveAndFlush(any());
        verifyNoInteractions(cartShopVoucherService);
    }

    @Test
    void checkout_shouldRejectEmptySelectionWithoutCreatingOrdersOrReservingStock() {
        givenLockedCart(emptyCart());

        assertThrows(NoSelectedCartItemsException.class, () ->
            service.checkout(1L, checkoutRequest())
        );

        verifyNoInteractions(checkoutService, addressService, productVariantService);
        verify(cartRepository, never()).saveAndFlush(any());
    }

    @Test
    void checkout_shouldPreserveCart_whenDeliveryAddressDoesNotBelongToUser() {
        Cart cart = givenLockedCart(cartWithVouchers());
        CheckoutRequest request = checkoutRequest();
        doThrow(new ResourceNotFoundException("Address"))
            .when(addressService)
            .getAddressEntity(1L, request.getAddressId());

        assertThrows(ResourceNotFoundException.class, () -> service.checkout(1L, request));

        assertThat(cart.getCartItems()).hasSize(1);
        assertThat(cart.getPlatformVoucher()).isNotNull();
        assertThat(cart.getShopVouchers()).hasSize(1);

        verify(productVariantService).lockStock(List.of(4L));
        verify(productVariantService, never()).reserveStock(anyLong(), anyInt());
        verifyNoInteractions(checkoutService, cartItemService, cartShopVoucherService);
        verify(cartRepository, never()).saveAndFlush(any());
    }

    @Test
    void checkout_shouldPreserveCart_whenCheckoutCreationFails() {
        Cart cart = givenLockedCart(cartWithVouchers());
        CheckoutRequest request = checkoutRequest();
        Address deliveryAddress = address();
        when(addressService.getAddressEntity(1L, request.getAddressId())).thenReturn(
            deliveryAddress
        );
        when(checkoutService.createCheckout(cart, request, deliveryAddress)).thenThrow(
            new InsufficientStockException("Stock")
        );

        assertThrows(InsufficientStockException.class, () -> service.checkout(1L, request));

        assertThat(cart.getCartItems()).hasSize(1);
        assertThat(cart.getPlatformVoucher()).isNotNull();
        assertThat(cart.getShopVouchers()).hasSize(1);

        verify(productVariantService).lockStock(List.of(4L));
        verify(productVariantService, never()).reserveStock(anyLong(), anyInt());
        verifyNoInteractions(cartItemService, cartShopVoucherService);
        verify(cartRepository, never()).saveAndFlush(any());
    }

    private void stubCreatedCheckout(Cart cart, CheckoutRequest request, Checkout checkout) {
        Address deliveryAddress = address();
        when(addressService.getAddressEntity(1L, request.getAddressId())).thenReturn(deliveryAddress);
        when(checkoutService.createCheckout(cart, request, deliveryAddress)).thenReturn(checkout);
    }

    private CartItem addCheckoutItem(Cart cart, Checkout checkout, Long variantId, int quantity) {
        OrderItem first = checkout.getOrders().getFirst().getOrderItems().getFirst();
        OrderItem second = new OrderItem();
        second.setProductVariant(inStockVariant());
        second.getProductVariant().setId(variantId);
        second.setQuantity(quantity);
        second.setOrder(checkout.getOrders().getFirst());
        CartItem item = selectedCartItem();
        item.setId(14L);
        item.setCart(cart);
        item.setProductVariant(second.getProductVariant());
        item.setQuantity(quantity);
        cart.getCartItems().add(item);
        checkout.getOrders().getFirst().setOrderItems(List.of(first, second));
        return item;
    }

    private Cart givenLockedCart(Cart cart) {
        givenReadableCart(cart);
        when(cartRepository.findForUpdateByUserId(1L)).thenReturn(Optional.of(cart));
        return cart;
    }

    private Cart givenReadableCart(Cart cart) {
        when(userService.getUserEntity(1L)).thenReturn(cart.getUser());
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        return cart;
    }
}
