package com.example.demo.cart.service;

import static com.example.demo.testdata.cart.CartTestData.cart;
import static com.example.demo.testdata.cart.CartTestData.cartItemRequest;
import static com.example.demo.testdata.cart.CartTestData.cartWithMixedSelection;
import static com.example.demo.testdata.cart.CartTestData.cartWithSelectedItems;
import static com.example.demo.testdata.cart.CartTestData.emptyCart;
import static com.example.demo.testdata.cart.CartTestData.selectedCartItem;
import static com.example.demo.testdata.catalog.ProductTestData.inStockVariant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.cart.converter.CartItemConverter;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.repository.CartItemRepository;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.catalog.service.ProductVariantService;
import com.example.demo.common.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartItemServiceImplTest {

    @Mock
    CartItemRepository cartItemRepository;

    @Mock
    ProductVariantService productVariantService;

    private CartItemServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CartItemServiceImpl(
            cartItemRepository,
            productVariantService,
            new CartItemConverter()
        );
    }

    @Test
    void addCartItem_shouldCreateSelectedItemAndAssociateCartAndVariant() {
        Cart cart = emptyCart();
        ProductVariant variant = inStockVariant();
        Instant before = Instant.now();

        service.addCartItem(cart, variant, cartItemRequest());

        assertThat(cart.getCartItems()).hasSize(1);

        CartItem item = cart.getCartItems().getFirst();

        assertThat(item.getCart()).isSameAs(cart);
        assertThat(item.getProductVariant()).isSameAs(variant);
        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(item.getIsSelected()).isTrue();
        assertThat(item.getAddedAt()).isBetween(before, Instant.now());

        verify(cartItemRepository).save(item);
    }

    @Test
    void addCartItem_shouldMergeQuantityWithoutDuplicatingExistingItem() {
        Cart cart = cartWithSelectedItems();
        CartItem item = cart.getCartItems().getFirst();
        when(cartItemRepository.findByCartUserIdAndProductVariantId(1L, 4L)).thenReturn(
            Optional.of(item)
        );

        service.addCartItem(cart, item.getProductVariant(), cartItemRequest());

        assertThat(cart.getCartItems()).containsExactly(item);
        assertThat(item.getQuantity()).isEqualTo(4);

        verify(productVariantService).validateQuantity(item.getProductVariant(), 4L);
    }

    @Test
    void addCartItem_shouldPreserveExistingItem_whenMergedQuantityExceedsStock() {
        CartItem item = selectedCartItem();
        when(cartItemRepository.findByCartUserIdAndProductVariantId(1L, 4L)).thenReturn(
            Optional.of(item)
        );
        doNothing()
            .when(productVariantService)
            .validateQuantity(item.getProductVariant(), Integer.valueOf(2));
        doThrow(new InsufficientStockException("Stock"))
            .when(productVariantService)
            .validateQuantity(item.getProductVariant(), 4L);

        assertThrows(InsufficientStockException.class, () ->
            service.addCartItem(item.getCart(), item.getProductVariant(), cartItemRequest())
        );

        assertThat(item.getQuantity()).isEqualTo(2);

        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void getCartItemEntity_shouldReturnOwnedItem() {
        CartItem item = selectedCartItem();
        when(cartItemRepository.findByCartUserIdAndId(1L, 13L)).thenReturn(Optional.of(item));

        assertThat(service.getCartItemEntity(1L, 13L)).isSameAs(item);
    }

    @Test
    void getCartItemEntity_shouldRejectMissingOrForeignItem() {
        assertThrows(ResourceNotFoundException.class, () -> service.getCartItemEntity(2L, 13L));
    }

    @Test
    void deleteCartItem_shouldDeleteRowAndRemoveItemFromCart() {
        CartItem item = selectedCartItem();
        service.deleteCartItem(item);

        assertThat(item.getCart().getCartItems()).isEmpty();

        verify(cartItemRepository).delete(item);
    }

    @Test
    void updateCartItem_shouldReplaceQuantity_whenVariantIsUnchanged() {
        CartItem item = selectedCartItem();
        CartItemRequest request = cartItemRequest();
        request.setQuantity(4);
        when(productVariantService.getProductVariantEntity(4L)).thenReturn(item.getProductVariant());
        service.updateCartItem(item, request);

        assertThat(item.getQuantity()).isEqualTo(4);

        verify(productVariantService).validateQuantity(
            item.getProductVariant(),
            Integer.valueOf(4)
        );
    }

    @Test
    void updateCartItem_shouldSwitchVariant_whenTargetIsNotInCart() {
        CartItem item = selectedCartItem();
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(5L);
        ProductVariant target = inStockVariant();
        target.setId(5L);
        when(productVariantService.getProductVariantEntity(5L)).thenReturn(target);
        service.updateCartItem(item, request);

        assertThat(item.getProductVariant()).isSameAs(target);
        assertThat(item.getQuantity()).isEqualTo(2);

        verify(productVariantService).validateQuantity(target, Integer.valueOf(2));
    }

    @Test
    void updateCartItem_shouldPreserveItem_whenUnchangedVariantHasInsufficientStock() {
        CartItem item = selectedCartItem();
        ProductVariant originalVariant = item.getProductVariant();
        CartItemRequest request = cartItemRequest();
        request.setQuantity(9);
        when(productVariantService.getProductVariantEntity(4L)).thenReturn(originalVariant);
        doThrow(new InsufficientStockException("Stock"))
            .when(productVariantService)
            .validateQuantity(originalVariant, Integer.valueOf(9));

        assertThrows(InsufficientStockException.class, () -> service.updateCartItem(item, request));

        assertThat(item.getProductVariant()).isSameAs(originalVariant);
        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(item.getCart().getCartItems()).containsExactly(item);

        verifyNoInteractions(cartItemRepository);
    }

    @Test
    void updateCartItem_shouldPreserveItem_whenNewVariantHasInsufficientStock() {
        CartItem item = selectedCartItem();
        ProductVariant originalVariant = item.getProductVariant();
        ProductVariant target = inStockVariant();
        target.setId(5L);
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(5L);
        request.setQuantity(9);
        when(productVariantService.getProductVariantEntity(5L)).thenReturn(target);
        doThrow(new InsufficientStockException("Stock"))
            .when(productVariantService)
            .validateQuantity(target, Integer.valueOf(9));

        assertThrows(InsufficientStockException.class, () -> service.updateCartItem(item, request));

        assertThat(item.getProductVariant()).isSameAs(originalVariant);
        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(item.getCart().getCartItems()).containsExactly(item);

        verify(cartItemRepository, never()).save(any());
        verify(cartItemRepository, never()).delete(any());
    }

    @Test
    void updateCartItem_shouldMergeIntoTargetVariantUsingRequestedQuantity() {
        Cart cart = cartWithMixedSelection();
        CartItem original = cart.getCartItems().getFirst();
        CartItem target = cart.getCartItems().getLast();
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(5L);
        request.setQuantity(4);
        when(productVariantService.getProductVariantEntity(5L)).thenReturn(target.getProductVariant());
        when(cartItemRepository.findByCartUserIdAndProductVariantId(1L, 5L)).thenReturn(
            Optional.of(target)
        );

        service.updateCartItem(original, request);

        assertThat(target.getQuantity()).isEqualTo(6);
        assertThat(target.getProductVariant().getId()).isEqualTo(5L);
        assertThat(cart.getCartItems()).containsExactly(target);

        verify(productVariantService).validateQuantity(target.getProductVariant(), 6L);
        verify(cartItemRepository).delete(original);
    }

    @Test
    void updateCartItem_shouldPreserveBothItems_whenMergedQuantityExceedsStock() {
        Cart cart = cartWithMixedSelection();
        CartItem original = cart.getCartItems().getFirst();
        CartItem target = cart.getCartItems().getLast();
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(5L);
        request.setQuantity(4);
        when(productVariantService.getProductVariantEntity(5L)).thenReturn(target.getProductVariant());
        when(cartItemRepository.findByCartUserIdAndProductVariantId(1L, 5L)).thenReturn(
            Optional.of(target)
        );
        doThrow(new InsufficientStockException("Stock"))
            .when(productVariantService)
            .validateQuantity(target.getProductVariant(), 6L);

        assertThrows(InsufficientStockException.class, () ->
            service.updateCartItem(original, request)
        );

        assertThat(original.getQuantity()).isEqualTo(2);
        assertThat(target.getQuantity()).isEqualTo(2);
        assertThat(cart.getCartItems()).containsExactly(original, target);

        verify(cartItemRepository, never()).save(any());
        verify(cartItemRepository, never()).delete(any());
    }

    @Test
    void updateCartItem_shouldPreserveBothItems_whenMergedQuantityExceedsIntegerRange() {
        Cart cart = cartWithMixedSelection();
        CartItem original = cart.getCartItems().getFirst();
        CartItem target = cart.getCartItems().getLast();
        target.setQuantity(Integer.MAX_VALUE);
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(target.getProductVariant().getId());
        request.setQuantity(1);
        when(productVariantService.getProductVariantEntity(target.getProductVariant().getId()))
            .thenReturn(target.getProductVariant());
        when(cartItemRepository.findByCartUserIdAndProductVariantId(
            cart.getUser().getId(), target.getProductVariant().getId()
        )).thenReturn(Optional.of(target));
        doThrow(new InsufficientStockException("Quantity exceeds available stock"))
            .when(productVariantService)
            .validateQuantity(target.getProductVariant(), (long) Integer.MAX_VALUE + 1);

        assertThrows(InsufficientStockException.class, () -> service.updateCartItem(original, request));

        assertThat(original.getQuantity()).isEqualTo(2);
        assertThat(target.getQuantity()).isEqualTo(Integer.MAX_VALUE);
        assertThat(cart.getCartItems()).containsExactly(original, target);
        verify(cartItemRepository, never()).save(any());
        verify(cartItemRepository, never()).delete(any());
    }

    @ParameterizedTest(name = "unavailable target variant={0}")
    @ValueSource(longs = { 4L, 5L })
    void updateCartItem_shouldPreserveCart_whenTargetProductOrShopIsInactive(Long targetVariantId) {
        Cart cart = cartWithMixedSelection();
        CartItem original = cart.getCartItems().getFirst();
        CartItem existingTarget = cart.getCartItems().getLast();
        ProductVariant originalVariant = original.getProductVariant();
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(targetVariantId);
        request.setQuantity(4);
        when(productVariantService.getProductVariantEntity(targetVariantId))
            .thenThrow(new ResourceNotFoundException("Product variant not found"));

        assertThrows(ResourceNotFoundException.class, () -> service.updateCartItem(original, request));

        assertThat(original.getProductVariant()).isSameAs(originalVariant);
        assertThat(original.getQuantity()).isEqualTo(2);
        assertThat(existingTarget.getQuantity()).isEqualTo(2);
        assertThat(cart.getCartItems()).containsExactly(original, existingTarget);
        verifyNoInteractions(cartItemRepository);
    }

    @Test
    void getSelectedCartItemEntitiesForShop_shouldReturnSelectedItemsForOwnerAndShop() {
        List<CartItem> items = List.of(selectedCartItem());
        when(
            cartItemRepository.findByCartUserIdAndProductVariantProductShopIdAndIsSelectedTrue(
                1L,
                2L
            )
        ).thenReturn(items);

        assertThat(service.getSelectedCartItemEntitiesForShop(1L, 2L)).isSameAs(items);
    }
}
