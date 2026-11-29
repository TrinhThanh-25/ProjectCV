package com.example.demo.testdata.cart;

import static com.example.demo.testdata.catalog.ProductTestData.inStockVariant;
import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.promotion.VoucherTestData.activePlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.activeShopVoucher;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static com.example.demo.testdata.shop.ShopTestData.shop;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.cart.entity.CartShopVoucher;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.shop.entity.Shop;
import java.math.BigDecimal;
import java.util.List;

public final class CartTestData {

    private CartTestData() {}

    public static CartItem cartItem(Long id, Shop shop, Integer quantity, Boolean selected) {
        ProductVariant variant = variant();
        variant.getProduct().setShop(shop);
        return CartItem.builder()
            .id(id)
            .productVariant(variant)
            .quantity(quantity)
            .isSelected(selected)
            .build();
    }

    public static Cart cart(List<CartItem> items) {
        Cart cart = new Cart();
        cart.setId(11L);
        cart.setCartItems(items);
        return cart;
    }

    public static Cart emptyCart() {
        Cart cart = new Cart();
        cart.setId(11L);
        cart.setUser(activeUser());
        cart.getUser().setCart(cart);
        return cart;
    }

    public static CartItem selectedCartItem() {
        return addItem(emptyCart(), inStockVariant(), true);
    }

    public static CartItem unselectedCartItem() {
        return addItem(emptyCart(), inStockVariant(), false);
    }

    public static Cart cartWithSelectedItems() {
        return selectedCartItem().getCart();
    }

    public static Cart cartWithMixedSelection() {
        Cart cart = cartWithSelectedItems();
        ProductVariant variant = inStockVariant();
        variant.setId(5L);
        variant
            .getProduct()
            .setShop(cart.getCartItems().getFirst().getProductVariant().getProduct().getShop());
        addItem(cart, variant, false);
        return cart;
    }

    public static Cart cartWithVouchers() {
        Cart cart = cartWithSelectedItems();
        cart.setPlatformVoucher(activePlatformVoucher());
        Shop shop = cart.getCartItems().getFirst().getProductVariant().getProduct().getShop();
        ShopVoucher voucher = activeShopVoucher();
        voucher.setShop(shop);
        CartShopVoucher selection = new CartShopVoucher();
        selection.setId(12L);
        selection.setCart(cart);
        selection.setShopVoucher(voucher);
        cart.getShopVouchers().add(selection);
        return cart;
    }

    public static Cart cartWithPlatformVoucher(int quantity) {
        Cart cart = emptyCart();
        CartItem item = addItem(cart, variant(), true);
        item.setQuantity(quantity);
        cart.setPlatformVoucher(activePlatformVoucher());
        return cart;
    }

    public static Cart cartForMultiShopCheckout() {
        Cart cart = emptyCart();
        cart.setPlatformVoucher(activePlatformVoucher());
        Shop first = shop();
        Shop second = shop();
        second.setId(22L);
        Shop unselected = shop();
        unselected.setId(33L);
        addItem(cart, variantForShop(first), true);
        addItem(cart, variantForShop(first), true);
        addItem(cart, variantForShop(second), true);
        addItem(cart, variantForShop(unselected), false);
        return cart;
    }

    public static CartItemRequest cartItemRequest() {
        return cartItemRequest(4L, 2);
    }

    public static CartItemRequest cartItemRequest(Long variantId, Integer quantity) {
        CartItemRequest request = new CartItemRequest();
        request.setProductVariantId(variantId);
        request.setQuantity(quantity);
        return request;
    }

    public static CheckoutRequest checkoutRequest() {
        return checkoutRequest(2L);
    }

    public static CheckoutRequest checkoutRequest(Long addressId) {
        CheckoutRequest request = new CheckoutRequest();
        request.setAddressId(addressId);
        request.setPaymentMethod(PaymentMethod.COD);
        return request;
    }

    public static SelectionRequest selectionRequest(boolean selected) {
        SelectionRequest request = new SelectionRequest();
        request.setSelected(selected);
        return request;
    }

    public static CartPlatformVoucherRequest platformVoucherRequest() {
        CartPlatformVoucherRequest request = new CartPlatformVoucherRequest();
        request.setPlatformVoucherId(7L);
        return request;
    }

    public static CartShopVoucherRequest shopVoucherRequest() {
        CartShopVoucherRequest request = new CartShopVoucherRequest();
        request.setShopVoucherId(8L);
        return request;
    }

    public static CartResponse cartResponse() {
        return CartResponse.builder()
            .id(11L)
            .shops(List.of())
            .selectedCount(0)
            .totalQuantity(0L)
            .merchandiseTotal(BigDecimal.ZERO)
            .shopDiscountTotal(BigDecimal.ZERO)
            .platformDiscountTotal(BigDecimal.ZERO)
            .discountTotal(BigDecimal.ZERO)
            .totalPrice(BigDecimal.ZERO)
            .build();
    }

    private static CartItem addItem(Cart cart, ProductVariant variant, boolean selected) {
        CartItem item = CartItem.builder()
            .id(13L + cart.getCartItems().size())
            .cart(cart)
            .productVariant(variant)
            .quantity(2)
            .isSelected(selected)
            .addedAt(EVENT_TIME)
            .build();
        cart.getCartItems().add(item);
        return item;
    }

    private static ProductVariant variantForShop(Shop shop) {
        ProductVariant variant = variant();
        variant.getProduct().setShop(shop);
        return variant;
    }
}
