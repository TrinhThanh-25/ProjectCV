package com.example.demo.cart.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.testdata.cart.CartTestData;
import com.example.demo.user.enums.PermissionName;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

class CartControllerIT extends ApiIntegrationSupport {

    private ProductFixtures.Catalog catalog;
    private Long buyer;
    private Long cart;
    private Long item;
    private Long address;

    @BeforeEach
    void setUpCart() {
        catalog = products.catalog();
        buyer = identities.user(PermissionName.CART_MANAGE);
        address = users.address(buyer, true);
        cart = carts.cart(buyer);
        item = carts.item(cart, catalog.variantId(), 2, true);
    }

    @Test
    void getCart_shouldReturnCurrentPricesInventoryAndSelectedTotals() throws Exception {
        mvc.perform(get("/api/me/cart").cookie(accessToken(buyer)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(cart))
            .andExpect(jsonPath("$.merchandiseTotal").value(200))
            .andExpect(jsonPath("$.shops[0].items[0].availableStock").value(8));
    }

    @Test
    void addCartItem_shouldSetQuantityWithoutDuplicateRows() throws Exception {
        mvc.perform(
            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(itemRequest(1)))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalQuantity").value(1));

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM cart_items WHERE cart_id=?",
                Integer.class,
                cart
            )
        ).isEqualTo(1);
    }

    @Test
    void addCartItem_shouldReturnConflictAndPreserveCart_whenMergedQuantityExceedsStock()
        throws Exception {
        mvc.perform(
            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(itemRequest(Integer.MAX_VALUE)))
        ).andExpect(status().isConflict());

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(2);
    }

    @ParameterizedTest(name = "quantity={0}")
    @NullSource
    @ValueSource(ints = { 0, -1 })
    void addCartItem_shouldRejectInvalidQuantityBeforeWriting(Integer quantity) throws Exception {
        mvc.perform(
            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(itemRequest(quantity)))
        ).andExpect(status().isBadRequest());

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(2);
    }

    @Test
    void updateCartItem_shouldCommitReplacementQuantity() throws Exception {
        mvc.perform(
            withCsrf(put("/api/me/cart/items/{id}/quantity", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("quantity", 3)))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalQuantity").value(3));

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(3);
    }

    @Test
    void updateCartItem_shouldReturnNotFoundAndPreserveItem_whenCallerIsNotOwner()
        throws Exception {
        Long other = identities.user(PermissionName.CART_MANAGE);

        mvc.perform(
            withCsrf(put("/api/me/cart/items/{id}/quantity", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(other))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("quantity", 3)))
        ).andExpect(status().isNotFound());

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(2);
    }

    @Test
    void deleteCartItem_shouldCommitRemovalAndReturnNoContent() throws Exception {
        mvc.perform(withCsrf(delete("/api/me/cart/items/{id}", item)).cookie(accessToken(buyer)))
            .andExpect(status().isNoContent());

        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM cart_items WHERE id=?", Integer.class, item)
        ).isZero();
    }

    @Test
    void updateItemSelection_shouldPersistSelectionAndExcludeItemFromTotals() throws Exception {
        SelectionRequest request = new SelectionRequest();
        request.setSelected(false);

        mvc.perform(
            withCsrf(put("/api/me/cart/items/{id}/selection", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.merchandiseTotal").value(0));

        assertThat(
            jdbc.queryForObject(
                "SELECT is_selected FROM cart_items WHERE id=?",
                Boolean.class,
                item
            )
        ).isFalse();
    }

    @ParameterizedTest(name = "selected={0}")
    @ValueSource(booleans = { true, false })
    void updateAllSelections_shouldCommitSelectionForEveryItem(boolean selected) throws Exception {
        SelectionRequest request = new SelectionRequest();
        request.setSelected(selected);

        mvc.perform(
            withCsrf(put("/api/me/cart/selection")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isOk());

        assertThat(
            jdbc.queryForList(
                "SELECT is_selected FROM cart_items WHERE cart_id=?",
                Boolean.class,
                cart
            )
        ).containsOnly(selected);
    }

    @Test
    void applyPlatformVoucher_shouldPersistOwnedSelectionAndReturnDiscount() throws Exception {
        Long voucher = vouchers.platformVoucher(10);
        vouchers.allocation(buyer, voucher, 1);
        CartPlatformVoucherRequest request = new CartPlatformVoucherRequest();
        request.setPlatformVoucherId(voucher);

        mvc.perform(
            withCsrf(put("/api/me/cart/platform-voucher")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.platformDiscountTotal").value(20));

        assertThat(
            jdbc.queryForObject(
                "SELECT platform_voucher_id FROM carts WHERE id=?",
                Long.class,
                cart
            )
        ).isEqualTo(voucher);
    }

    @Test
    void removePlatformVoucher_shouldCommitClearedSelection() throws Exception {
        Long voucher = vouchers.platformVoucher(10);
        jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", voucher, cart);

        mvc.perform(withCsrf(delete("/api/me/cart/platform-voucher")).cookie(accessToken(buyer)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.platformDiscountTotal").value(0));

        assertThat(
            jdbc.queryForObject(
                "SELECT platform_voucher_id FROM carts WHERE id=?",
                Long.class,
                cart
            )
        ).isNull();
    }

    @Test
    void applyShopVoucher_shouldReplaceExistingSelectionAndReturnDiscount() throws Exception {
        Long previous = vouchers.shopVoucher(catalog.shopId(), 10);
        Long voucher = vouchers.shopVoucher(catalog.shopId(), 10);
        carts.shopVoucher(cart, previous);
        CartShopVoucherRequest request = new CartShopVoucherRequest();
        request.setShopVoucherId(voucher);

        mvc.perform(
            withCsrf(put("/api/me/cart/shops/{shop}/voucher", catalog.shopId()).header("Idempotency-Key", java.util.UUID.randomUUID().toString()))
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shopDiscountTotal").value(20));

        assertThat(
            jdbc.queryForList(
                "SELECT shop_voucher_id FROM cart_shop_vouchers WHERE cart_id=?",
                Long.class,
                cart
            )
        ).containsExactly(voucher);
    }

    @Test
    void removeShopVoucher_shouldCommitOrphanRemoval() throws Exception {
        Long voucher = vouchers.shopVoucher(catalog.shopId(), 10);
        carts.shopVoucher(cart, voucher);

        mvc.perform(
            withCsrf(delete("/api/me/cart/shops/{shop}/voucher", catalog.shopId())).cookie(
                accessToken(buyer)
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shopDiscountTotal").value(0));

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM cart_shop_vouchers WHERE cart_id=?",
                Integer.class,
                cart
            )
        ).isZero();
    }

    @Test
    void checkout_shouldCommitOrdersVoucherSnapshotsAndPaymentAndReserveOnlySelectedItems()
        throws Exception {
        ProductFixtures.Catalog unselected = products.catalog();
        Long remainingItem = carts.item(cart, unselected.variantId(), 1, false);
        Long platform = vouchers.platformVoucher(10);
        Long shop = vouchers.shopVoucher(catalog.shopId(), 10);
        vouchers.allocation(buyer, platform, 1);
        carts.shopVoucher(cart, shop);
        jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", platform, cart);

        mvc.perform(
            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(checkoutRequest()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalQuantity").value(1))
            .andExpect(jsonPath("$.selectedCount").value(0));

        assertThat(
            jdbc.queryForList("SELECT id FROM cart_items WHERE cart_id=?", Long.class, cart)
        ).containsExactly(remainingItem);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(4);
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT order_status FROM orders", String.class)).isEqualTo(
            "PENDING"
        );
        assertThat(
            jdbc.queryForObject("SELECT payment_status FROM payments", String.class)
        ).isEqualTo("PENDING");
        assertThat(
            jdbc.queryForObject("SELECT amount FROM payments", BigDecimal.class)
        ).isEqualByComparingTo("10162");
        assertThat(
            jdbc.queryForObject(
                "SELECT applied_discount FROM platform_voucher_redemptions",
                BigDecimal.class
            )
        ).isEqualByComparingTo("18");
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=?",
                Integer.class,
                buyer
            )
        ).isZero();
    }

    @Test
    void checkout_shouldRollBackCreatedRecordsAndPreserveCart_whenQuotaIsExhausted()
        throws Exception {
        Long voucher = vouchers.platformVoucher(0);
        vouchers.allocation(buyer, voucher, 1);
        jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", voucher, cart);

        mvc.perform(
            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(checkoutRequest()))
        ).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM checkouts", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class)).isZero();
        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=?",
                Integer.class,
                buyer
            )
        ).isEqualTo(1);
    }

    @Test
    void checkout_shouldReturnNotFoundAndPreserveCart_whenAddressBelongsToAnotherUser()
        throws Exception {
        Long other = users.user();
        CheckoutRequest request = checkoutRequest();
        request.setAddressId(users.address(other, true));

        mvc.perform(
            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM checkouts", Integer.class)).isZero();
        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(2);
    }

    @Test
    void checkout_shouldReturnBadRequest_whenNoItemsAreSelected() throws Exception {
        jdbc.update("UPDATE cart_items SET is_selected=false WHERE id=?", item);

        mvc.perform(
            withCsrf(post("/api/me/cart/checkout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(checkoutRequest()))
        ).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM checkouts", Integer.class)).isZero();
    }

    @Test
    void addCartItem_shouldRejectMalformedJsonWithoutChangingCart() throws Exception {
        mvc.perform(
            withCsrf(post("/api/me/cart/items")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":")
        ).andExpect(status().isBadRequest());

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(2);
    }

    @Test
    void getCart_shouldReturnForbidden_whenPermissionIsMissing() throws Exception {
        jdbc.update("DELETE FROM role_permissions");

        mvc.perform(get("/api/me/cart").cookie(accessToken(buyer))).andExpect(
            status().isForbidden()
        );
    }

    @Test
    void updateCartItem_shouldMergeIntoDestinationVariantWithoutKeepingSourceRow()
        throws Exception {
        ProductFixtures.Catalog destination = products.catalog();
        Long target = carts.item(cart, destination.variantId(), 3, true);
        CartItemRequest request = itemRequest(4);
        request.setProductVariantId(destination.variantId());

        mvc.perform(
            withCsrf(post("/api/me/cart/items/{id}/change-variant", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("targetProductVariantId", request.getProductVariantId())))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cart.totalQuantity").value(1));

        assertThat(
            jdbc.queryForList("SELECT id FROM cart_items WHERE cart_id=?", Long.class, cart)
        ).containsExactly(target);
        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, target)
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT product_variant_id FROM cart_items WHERE id=?",
                Long.class,
                target
            )
        ).isEqualTo(destination.variantId());
    }

    @Test
    void updateCartItem_shouldReplaceVariant_whenDestinationIsNotAlreadyInCart() throws Exception {
        ProductFixtures.Catalog destination = products.catalog();
        CartItemRequest request = itemRequest(4);
        request.setProductVariantId(destination.variantId());

        mvc.perform(
            withCsrf(post("/api/me/cart/items/{id}/change-variant", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("targetProductVariantId", request.getProductVariantId())))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cart.totalQuantity").value(1));

        assertThat(
            jdbc.queryForObject(
                "SELECT product_variant_id FROM cart_items WHERE id=?",
                Long.class,
                item
            )
        ).isEqualTo(destination.variantId());
    }

    @Test
    void updateCartItem_shouldPreserveBothItems_whenDestinationHasNoStock()
        throws Exception {
        ProductFixtures.Catalog destination = products.catalog();
        Long target = carts.item(cart, destination.variantId(), 3, true);
        jdbc.update("UPDATE inventories SET on_hand_quantity=0, reserved_quantity=0 WHERE product_variant_id=?",
            destination.variantId());
        CartItemRequest request = itemRequest(6);
        request.setProductVariantId(destination.variantId());

        mvc.perform(
            withCsrf(post("/api/me/cart/items/{id}/change-variant", item)).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(buyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("targetProductVariantId", request.getProductVariantId())))
        ).andExpect(status().isConflict());

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, item)
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, target)
        ).isEqualTo(3);
    }

    private CartItemRequest itemRequest(Integer quantity) {
        return CartTestData.cartItemRequest(catalog.variantId(), quantity);
    }

    private CheckoutRequest checkoutRequest() {
        return CartTestData.checkoutRequest(address);
    }
}
