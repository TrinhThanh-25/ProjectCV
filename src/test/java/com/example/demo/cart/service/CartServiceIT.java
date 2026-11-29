package com.example.demo.cart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.testdata.cart.CartTestData;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class CartServiceIT extends ServiceIntegrationSupport {

    @Autowired
    CartService service;

    private ProductFixtures.Catalog catalog;

    private CartFixtures carts;

    private VoucherFixtures vouchers;

    private Long buyerId;

    private Long cartId;

    private Long itemId;

    private Long addressId;

    @BeforeEach
    void setUpFixtures() {
        UserFixtures users = new UserFixtures(entityManager, transactionManager);
        buyerId = users.user();
        addressId = users.address(buyerId, true);
        catalog = new ProductFixtures(entityManager, transactionManager).catalog();
        carts = new CartFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
        cartId = carts.cart(buyerId);
        itemId = carts.item(cartId, catalog.variantId(), 2, true);
    }

    @Test
    void getCart_shouldReturnCurrentPricesAndSelectedTotalsOutsideTransaction() {
        CartResponse response = service.getCart(buyerId);

        assertThat(response.getId()).isEqualTo(cartId);
        assertThat(response.getShops()).hasSize(1);
        assertThat(response.getMerchandiseTotal()).isEqualByComparingTo("200");
        assertThat(response.getTotalQuantity()).isEqualTo(2L);
    }

    @Test
    void addCartItem_shouldSetQuantityWithoutDuplicateRows() {
        CartItemRequest request = itemRequest(1);
        service.addCartItem(buyerId, request);
        service.addCartItem(buyerId, request);

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM cart_items WHERE cart_id=?",
                Integer.class,
                cartId
            )
        ).isEqualTo(1);
    }

    @Test
    void addCartItem_shouldPreserveCart_whenMergedQuantityExceedsAvailableStock() {
        CartItemRequest request = itemRequest(Integer.MAX_VALUE);

        assertThrows(InsufficientStockException.class, () -> service.addCartItem(buyerId, request));
        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isEqualTo(2);
    }

    @Test
    void updateCartItem_shouldCommitReplacementQuantity() {
        service.updateCartItemQuantity(buyerId, itemId, quantityRequest(3));

        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isEqualTo(3);
    }

    @Test
    void deleteCartItem_shouldCommitRemoval() {
        service.deleteCartItem(buyerId, itemId);

        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isZero();
    }

    @ParameterizedTest(name = "selected={0}")
    @ValueSource(booleans = { true, false })
    void updateItemSelection_shouldCommitRequestedSelection(boolean selected) {
        SelectionRequest request = new SelectionRequest();
        request.setSelected(selected);
        service.updateItemSelection(buyerId, itemId, request);

        assertThat(
            jdbc.queryForObject(
                "SELECT is_selected FROM cart_items WHERE id=?",
                Boolean.class,
                itemId
            )
        ).isEqualTo(selected);
    }

    @ParameterizedTest(name = "selected={0}")
    @ValueSource(booleans = { true, false })
    void updateAllSelections_shouldCommitSelectionForAllCartItems(boolean selected) {
        SelectionRequest request = new SelectionRequest();
        request.setSelected(selected);
        service.updateAllSelections(buyerId, request);

        assertThat(
            jdbc.queryForList(
                "SELECT is_selected FROM cart_items WHERE cart_id=?",
                Boolean.class,
                cartId
            )
        ).containsOnly(selected);
    }

    @Test
    void applyPlatformVoucher_shouldPersistOwnedEligibleVoucher() {
        Long voucherId = vouchers.platformVoucher(10);
        vouchers.allocation(buyerId, voucherId, 1);
        CartPlatformVoucherRequest request = new CartPlatformVoucherRequest();
        request.setPlatformVoucherId(voucherId);
        service.applyPlatformVoucher(buyerId, request);

        assertThat(
            jdbc.queryForObject(
                "SELECT platform_voucher_id FROM carts WHERE id=?",
                Long.class,
                cartId
            )
        ).isEqualTo(voucherId);
    }

    @Test
    void removePlatformVoucher_shouldClearStoredSelection() {
        Long voucherId = vouchers.platformVoucher(10);
        jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", voucherId, cartId);
        service.removePlatformVoucher(buyerId);

        assertThat(
            jdbc.queryForObject(
                "SELECT platform_voucher_id FROM carts WHERE id=?",
                Long.class,
                cartId
            )
        ).isNull();
    }

    @Test
    void applyShopVoucher_shouldReplaceExistingShopSelection() {
        Long first = vouchers.shopVoucher(catalog.shopId(), 10);
        Long second = vouchers.shopVoucher(catalog.shopId(), 10);
        carts.shopVoucher(cartId, first);
        CartShopVoucherRequest request = new CartShopVoucherRequest();
        request.setShopVoucherId(second);
        service.applyShopVoucher(buyerId, catalog.shopId(), request);

        assertThat(
            jdbc.queryForList(
                "SELECT shop_voucher_id FROM cart_shop_vouchers WHERE cart_id=?",
                Long.class,
                cartId
            )
        ).containsExactly(second);
    }

    @Test
    void removeShopVoucher_shouldCommitOrphanRemoval() {
        Long voucherId = vouchers.shopVoucher(catalog.shopId(), 10);
        carts.shopVoucher(cartId, voucherId);
        service.removeShopVoucher(buyerId, catalog.shopId());

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM cart_shop_vouchers WHERE cart_id=?",
                Integer.class,
                cartId
            )
        ).isZero();
    }

    @Test
    void createCartForUser_shouldReuseExistingCart() {
        User user = inTransaction(() -> entityManager.find(User.class, buyerId));
        service.createCartForUser(user);

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM carts WHERE user_id=?",
                Integer.class,
                buyerId
            )
        ).isEqualTo(1);
    }

    @Test
    void checkout_shouldCommitPendingOrderReserveStockAndRemoveOnlySelectedItems() {
        ProductFixtures.Catalog unselected = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        Long unselectedItem = carts.item(cartId, unselected.variantId(), 1, false);
        service.checkout(buyerId, checkoutRequest());

        assertThat(
            jdbc.queryForList("SELECT id FROM cart_items WHERE cart_id=?", Long.class, cartId)
        ).containsExactly(unselectedItem);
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
        assertThat(
            jdbc.queryForObject(
                "SELECT order_status FROM orders JOIN checkouts ON checkouts.id=orders.checkout_id WHERE checkouts.user_id=?",
                String.class,
                buyerId
            )
        ).isEqualTo("PENDING");
        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments JOIN orders ON orders.id=payments.order_id JOIN checkouts ON checkouts.id=orders.checkout_id WHERE checkouts.user_id=?",
                String.class,
                buyerId
            )
        ).isEqualTo("PENDING");
    }

    @Test
    void checkout_shouldRollBackOrdersAndPreserveCart_whenPlatformQuotaIsExhausted() {
        Long voucherId = vouchers.platformVoucher(0);
        vouchers.allocation(buyerId, voucherId, 1);
        jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", voucherId, cartId);

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.checkout(buyerId, checkoutRequest())
        );
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM checkouts WHERE user_id=?",
                Integer.class,
                buyerId
            )
        ).isZero();
        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(2);
    }

    @Test
    void checkout_shouldPreserveCartAndStock_whenAddressBelongsToAnotherUser() {
        UserFixtures users = new UserFixtures(entityManager, transactionManager);
        Long otherUserId = users.user();
        CheckoutRequest request = checkoutRequest();
        request.setAddressId(users.address(otherUserId, true));

        assertThrows(ResourceNotFoundException.class, () -> service.checkout(buyerId, request));

        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM checkouts WHERE user_id=?",
                Integer.class,
                buyerId
            )
        ).isZero();
        assertThat(
            jdbc.queryForObject("SELECT quantity FROM cart_items WHERE id=?", Integer.class, itemId)
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(2);
    }

    @Test
    void checkout_shouldRollBackAllWrites_whenDatabaseRejectsReservation() {
        ProductFixtures.Catalog second = new ProductFixtures(
            entityManager,
            transactionManager
        ).catalog();
        Long secondItemId = carts.item(cartId, second.variantId(), 2, true);
        Long voucherId = vouchers.platformVoucher(10);
        vouchers.allocation(buyerId, voucherId, 1);
        jdbc.update("UPDATE carts SET platform_voucher_id=? WHERE id=?", voucherId, cartId);
        // A test-only database failure occurs after order/payment creation, when stock changes flush.
        jdbc.execute(
            "ALTER TABLE inventories ADD CONSTRAINT test_checkout_reservation_limit CHECK (product_variant_id <> " +
                second.variantId() +
                " OR reserved_quantity <= 2)"
        );
        try {
            assertThrows(DataIntegrityViolationException.class, () ->
                service.checkout(buyerId, checkoutRequest())
            );

            assertThat(
                jdbc.queryForList(
                    "SELECT id FROM cart_items WHERE cart_id=? ORDER BY id",
                    Long.class,
                    cartId
                )
            ).containsExactly(itemId, secondItemId);
            assertThat(
                jdbc.queryForList(
                    "SELECT reserved_quantity FROM inventories WHERE product_variant_id IN (?,?) ORDER BY product_variant_id",
                    Integer.class,
                    catalog.variantId(),
                    second.variantId()
                )
            ).containsExactly(2, 2);
            assertThat(
                jdbc.queryForList(
                    "SELECT quantity FROM cart_items WHERE cart_id=?",
                    Integer.class,
                    cartId
                )
            ).containsOnly(2);
            assertThat(
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM checkouts WHERE user_id=?",
                    Integer.class,
                    buyerId
                )
            ).isZero();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isZero();
            assertThat(
                jdbc.queryForObject("SELECT COUNT(*) FROM order_items", Integer.class)
            ).isZero();
            assertThat(
                jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class)
            ).isZero();
            assertThat(
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM platform_voucher_redemptions",
                    Integer.class
                )
            ).isZero();
            assertThat(
                jdbc.queryForObject(
                    "SELECT quantity FROM user_platform_vouchers WHERE user_id=? AND platform_voucher_id=?",
                    Integer.class,
                    buyerId,
                    voucherId
                )
            ).isEqualTo(1);
            assertThat(
                jdbc.queryForObject(
                    "SELECT platform_voucher_id FROM carts WHERE id=?",
                    Long.class,
                    cartId
                )
            ).isEqualTo(voucherId);
        } finally {
            jdbc.execute("ALTER TABLE inventories DROP CONSTRAINT test_checkout_reservation_limit");
        }
    }

    private CartItemRequest itemRequest(int quantity) {
        return CartTestData.cartItemRequest(catalog.variantId(), quantity);
    }

    private CheckoutRequest checkoutRequest() {
        return CartTestData.checkoutRequest(addressId);
    }

    private com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest quantityRequest(int quantity) {
        var request = new com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest();
        request.setQuantity(quantity);
        return request;
    }
}
