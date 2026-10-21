package com.example.demo.cart.converter;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.util.ProductVariantUtils;
import com.example.demo.shop.entity.Shop;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CartItemConverter {

    public CartItem toEntity(CartItemRequest cartItemRequest) {
        return CartItem.builder().quantity(cartItemRequest.getQuantity()).isSelected(true).build();
    }

    public CartItemResponse toResponse(CartItem cartItem) {
        CartItemResponse.CartItemResponseBuilder cartItemResponseBuilder =
            CartItemResponse.builder()
                .id(cartItem.getId())
                .quantity(cartItem.getQuantity())
                .isSelected(Boolean.TRUE.equals(cartItem.getIsSelected()));

        ProductVariant variant = cartItem.getProductVariant();
        if (variant == null) {
            return cartItemResponseBuilder
                .availableStock(0)
                .isSoldOut(true)
                .isPurchasable(false)
                .build();
        }

        cartItemResponseBuilder
            .productVariantId(variant.getId())
            .productVariantName(variant.getOptionCombination())
            .unitPrice(variant.getSellingPrice());
        if (
            ProductVariantUtils.isValidPrice(variant.getSellingPrice()) &&
            cartItem.getQuantity() != null &&
            cartItem.getQuantity() > 0
        ) {
            cartItemResponseBuilder.totalPrice(
                variant.getSellingPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()))
            );
        }

        int availableStock = ProductVariantUtils.getAvailableStock(variant);
        cartItemResponseBuilder.availableStock(availableStock).isSoldOut(availableStock <= 0);

        Product product = variant.getProduct();
        Shop shop = product == null ? null : product.getShop();
        if (product != null) {
            cartItemResponseBuilder
                .productId(product.getId())
                .productName(product.getProductName())
                .productStatus(product.getProductStatus());
        }
        if (shop != null) {
            cartItemResponseBuilder
                .shopId(shop.getId())
                .shopName(shop.getShopName())
                .shopStatus(shop.getShopStatus());
        }

        return cartItemResponseBuilder
            .isPurchasable(ProductVariantUtils.isPurchasable(variant, cartItem.getQuantity()))
            .build();
    }

    public List<CartItemResponse> toResponseList(List<CartItem> cartItems) {
        return cartItems.stream().map(this::toResponse).toList();
    }

    public void updateEntity(CartItemRequest cartItemRequest, CartItem cartItem) {
        cartItem.setQuantity(cartItemRequest.getQuantity());
    }
}
