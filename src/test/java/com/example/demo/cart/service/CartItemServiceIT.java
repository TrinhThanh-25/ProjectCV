package com.example.demo.cart.service;

import static com.example.demo.testdata.cart.CartTestData.cartItemRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.cart.entity.CartItem;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartItemServiceIT extends ServiceIntegrationSupport {

    @Autowired
    CartItemService service;

    @Autowired
    CartService cartService;

    @Test
    void addCartItem_shouldCommitNewItemWithCartAndVariantLinks() {
        ProductFixtures.Catalog catalog = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        Long cartId = new CartFixtures(entityManager, transactionManager).cart(catalog.ownerId());
        ProductVariant variant = inTransaction(() -> {
            ProductVariant value = entityManager.find(ProductVariant.class, catalog.variantId());
            value.getInventory().getOnHandQuantity();
            return value;
        });
        // Resolve the lazy user before passing detached fixture arguments to the service.
        Cart cart = inTransaction(() -> {
            Cart value = entityManager.find(Cart.class, cartId);
            value.getUser().getId();
            value.getCartItems().size();
            return value;
        });
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(catalog.variantId());

        service.addCartItem(cart, variant, request);

        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM cart_items WHERE cart_id=? AND product_variant_id=?",
                Integer.class,
                cartId,
                catalog.variantId()
            )
        ).isEqualTo(2);
    }

    @Test
    void updateCartItem_shouldCommitReplacementQuantity() {
        ProductFixtures.Catalog catalog = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        CartFixtures carts = new CartFixtures(entityManager, transactionManager);
        Long cartId = carts.cart(catalog.ownerId());
        Long itemId = carts.item(cartId, catalog.variantId(), 2, true);
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(catalog.variantId());
        request.setQuantity(3);
        // Exercise the real aggregate entry point: CartItemService mutates its managed item.
        cartService.updateCartItemQuantity(catalog.ownerId(), itemId, quantityRequest(request.getQuantity()));

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isEqualTo(3);
    }

    @Test
    void updateCartItem_shouldRollBack_whenRequestedQuantityExceedsStock() {
        ProductFixtures.Catalog catalog = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        CartFixtures carts = new CartFixtures(entityManager, transactionManager);
        Long cartId = carts.cart(catalog.ownerId());
        Long itemId = carts.item(cartId, catalog.variantId(), 2, true);
        CartItemRequest request = cartItemRequest();
        request.setProductVariantId(catalog.variantId());
        request.setQuantity(9);
        CartItem item = service.getCartItemEntity(catalog.ownerId(), itemId);

        assertThrows(InsufficientStockException.class, () -> service.updateQuantity(item, request.getQuantity()));

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isEqualTo(2);
    }

    private com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest quantityRequest(int quantity) {
        var request = new com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest();
        request.setQuantity(quantity);
        return request;
    }
}
