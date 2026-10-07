package com.example.demo.cart.converter;

import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import java.util.List;
import org.springframework.stereotype.Component;
import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.response.CartItemResponse;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;

@Component
public class CartItemConverter {

    public CartItem toEntity(CartItemRequest cartItemRequest) {
        CartItem cartItem = new CartItem();
        cartItem.setQuantity(cartItemRequest.getQuantity());
        cartItem.setIsSelected(true);
        return cartItem;
    }

    public CartItemResponse toResponse(CartItem cartItem) {
        CartItemResponse cartItemResponse = new CartItemResponse();
        cartItemResponse.setId(cartItem.getId());
        cartItemResponse.setQuantity(cartItem.getQuantity());
        cartItemResponse.setIsSelected(Boolean.TRUE.equals(cartItem.getIsSelected()));

        ProductVariant variant = cartItem.getProductVariant();
        if (variant == null) {
            cartItemResponse.setAvailableStock(0);
            cartItemResponse.setIsSoldOut(true);
            cartItemResponse.setIsPurchasable(false);
            return cartItemResponse;
        }

        cartItemResponse.setProductVariantId(variant.getId());
        cartItemResponse.setProductVariantName(variant.getOptionCombination());
        cartItemResponse.setUnitPrice(variant.getSellingPrice());
        if (variant.getSellingPrice() != null && cartItem.getQuantity() != null) {
            cartItemResponse.setTotalPrice(
                    variant.getSellingPrice().multiply(java.math.BigDecimal.valueOf(cartItem.getQuantity()))
            );
        }

        int availableStock = calculateAvailableStock(variant.getInventory());
        cartItemResponse.setAvailableStock(availableStock);
        cartItemResponse.setIsSoldOut(availableStock <= 0);

        Product product = variant.getProduct();
        Shop shop = product == null ? null : product.getShop();
        if (product != null) {
            cartItemResponse.setProductId(product.getId());
            cartItemResponse.setProductName(product.getProductName());
            cartItemResponse.setProductStatus(product.getProductStatus());
        }
        if (shop != null) {
            cartItemResponse.setShopId(shop.getId());
            cartItemResponse.setShopName(shop.getShopName());
            cartItemResponse.setShopStatus(shop.getShopStatus());
        }

        boolean validQuantity = cartItem.getQuantity() != null
                && cartItem.getQuantity() > 0
                && cartItem.getQuantity() <= availableStock;
        cartItemResponse.setIsPurchasable(
                product != null
                        && product.getProductStatus() == ProductStatus.ACTIVE
                        && shop != null
                        && shop.getShopStatus() == ShopStatus.ACTIVE
                        && validQuantity
        );
        return cartItemResponse;
    }

    public List<CartItemResponse> toResponseList(List<CartItem> cartItems) {
        return cartItems.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            CartItemRequest cartItemRequest,
            CartItem cartItem
    ) {
        cartItem.setQuantity(cartItemRequest.getQuantity());
    }

    private int calculateAvailableStock(Inventory inventory) {
        if (inventory == null || inventory.getOnHandQuantity() == null) {
            return 0;
        }
        int reservedQuantity = inventory.getReservedQuantity() == null
                ? 0
                : inventory.getReservedQuantity();
        return Math.max(inventory.getOnHandQuantity() - reservedQuantity, 0);
    }

}
