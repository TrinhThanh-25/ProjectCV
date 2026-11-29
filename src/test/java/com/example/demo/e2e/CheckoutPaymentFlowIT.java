package com.example.demo.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.config.EndToEndIntegrationSupport;
import com.example.demo.config.FlowHttpClient;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.testdata.cart.CartTestData;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class CheckoutPaymentFlowIT extends EndToEndIntegrationSupport {

    @Test
    void checkoutToPayment_shouldPersistMultiShopDiscountSnapshotsAndConsumeOnlySelectedStock()
        throws Exception {
        // Prepare products from three shops.
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        ProductFixtures.Catalog unselected = products.catalog();
        // Register and add a delivery address.
        FlowHttpClient browser = browser();
        Long buyer = register(browser, "checkout-buyer");
        Long address = createAddress(browser, "Original delivery street");
        // View a product and add items to the cart.
        json(browser.get("/api/products/" + first.productId()), 200);
        addItem(browser, first, 2);
        addItem(browser, second, 1);
        Long remainingItem = addItem(browser, unselected, 1);
        // Leave one item unselected for checkout.
        SelectionRequest selection = new SelectionRequest();
        selection.setSelected(false);
        json(browser.put("/api/me/cart/items/" + remainingItem + "/selection", selection), 200);

        // Prepare and apply shop and platform vouchers.
        Long shopVoucher = vouchers.shopVoucher(first.shopId(), 10);
        Long platformVoucher = vouchers.platformVoucher(10);
        vouchers.allocation(buyer, platformVoucher, 1);
        CartShopVoucherRequest shopRequest = new CartShopVoucherRequest();
        shopRequest.setShopVoucherId(shopVoucher);
        json(browser.put("/api/me/cart/shops/" + first.shopId() + "/voucher", shopRequest), 200);
        applyPlatformVoucher(browser, platformVoucher);
        // Check cart prices and voucher discounts before checkout.
        JsonNode quotedCart = json(browser.get("/api/me/cart"), 200);
        assertThat(
            new BigDecimal(quotedCart.get("merchandiseTotal").asText())
        ).isEqualByComparingTo("300");
        assertThat(
            new BigDecimal(quotedCart.get("shopDiscountTotal").asText())
        ).isEqualByComparingTo("20");
        assertThat(
            new BigDecimal(quotedCart.get("platformDiscountTotal").asText())
        ).isEqualByComparingTo("28");
        assertThat(new BigDecimal(quotedCart.get("totalPrice").asText())).isEqualByComparingTo(
            "252"
        );

        // Checkout and keep only the unselected item in the cart.
        JsonNode remainingCart = json(
            browser.post("/api/me/cart/checkout", checkoutRequest(address), java.util.UUID.randomUUID().toString()),
            200
        );
        assertThat(remainingCart.get("totalQuantity").asInt()).isEqualTo(1);
        assertThat(remainingCart.get("selectedCount").asInt()).isZero();
        assertThat(
            remainingCart.get("shops").get(0).get("items").get(0).get("id").asLong()
        ).isEqualTo(remainingItem);
        // Verify stock reservations and committed voucher/payment snapshots.
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                first.variantId()
            )
        ).isEqualTo(4);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                second.variantId()
            )
        ).isEqualTo(3);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                unselected.variantId()
            )
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM cart_shop_vouchers", Integer.class)
        ).isZero();
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=?",
                Integer.class,
                buyer
            )
        ).isZero();
        assertThat(
            jdbc.queryForObject(
                "SELECT applied_discount FROM shop_voucher_redemptions",
                BigDecimal.class
            )
        ).isEqualByComparingTo("20");
        assertThat(
            jdbc.queryForObject(
                "SELECT applied_discount FROM platform_voucher_redemptions",
                BigDecimal.class
            )
        ).isEqualByComparingTo("28");
        assertThat(
            jdbc.queryForObject(
                "SELECT payable_total FROM checkouts WHERE user_id=?",
                BigDecimal.class,
                buyer
            )
        ).isEqualByComparingTo("20252");
        assertThat(
            jdbc.queryForObject("SELECT SUM(amount) FROM payments", BigDecimal.class)
        ).isEqualByComparingTo("20252");

        // Address edits after placement must not change the historical delivery snapshots.
        json(
            browser.put(
                "/api/me/addresses/" + address,
                addressRequest("Changed after checkout", true)
            ),
            200
        );
        // Load the placed orders.
        JsonNode placedOrders = json(browser.get("/api/me/orders"), 200).get("content");
        assertThat(placedOrders.size()).isEqualTo(2);
        Long firstOrder = placedOrders.get(0).get("id").asLong();
        // Reject payment without CSRF and preserve the pending payment.
        assertThat(
            browser.send("POST", "/api/me/orders/" + firstOrder + "/pay", null, false).statusCode()
        ).isEqualTo(403);
        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                firstOrder
            )
        ).isEqualTo("PENDING");

        // Check each order's snapshots, then pay with valid CSRF.
        for (JsonNode summary : placedOrders) {
            Long orderId = summary.get("id").asLong();
            JsonNode pending = json(browser.get("/api/me/orders/" + orderId), 200);
            assertThat(pending.get("orderStatus").asText()).isEqualTo("PENDING");
            assertThat(pending.get("payment").get("paymentStatus").asText()).isEqualTo("PENDING");
            assertThat(pending.get("deliveryAddressSnapshot").asText()).isEqualTo(
                "Original delivery street"
            );
            assertThat(pending.get("recipientNameSnapshot").asText()).isEqualTo("Flow recipient");
            assertThat(pending.get("items").size()).isEqualTo(1);
            assertThat(pending.get("items").get(0).get("productNameSnapshot").asText()).isEqualTo(
                "Test product"
            );
            assertThat(
                new BigDecimal(pending.get("payment").get("amount").asText())
            ).isEqualByComparingTo(new BigDecimal(pending.get("payableTotal").asText()));

            // Pay and verify payment success while delivery stays pending.
            assertThat(
                browser.post("/api/me/orders/" + orderId + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
            ).isEqualTo(200);
            JsonNode paid = json(browser.get("/api/me/orders/" + orderId), 200);
            assertThat(paid.get("payment").get("paymentStatus").asText()).isEqualTo("SUCCESS");
            assertThat(paid.get("payment").get("paidAt").isNull()).isFalse();
            assertThat(paid.get("orderStatus").asText()).isEqualTo("PENDING");
        }

        // Reject repeated payment without consuming stock twice.
        assertThat(
            browser.post("/api/me/orders/" + firstOrder + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
        ).isEqualTo(409);
        // Verify final inventory quantities and payment count.
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                first.variantId()
            )
        ).isEqualTo(10);
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                second.variantId()
            )
        ).isEqualTo(10);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                first.variantId()
            )
        ).isEqualTo(4);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                second.variantId()
            )
        ).isEqualTo(3);
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                unselected.variantId()
            )
        ).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class)).isEqualTo(
            2
        );
    }

    @Test
    void checkoutRetry_shouldPreserveLosingBuyersCartAndAllocation_whenAnotherBuyerConsumesLastVoucher()
        throws Exception {
        // Register two buyers and add delivery addresses.
        ProductFixtures.Catalog catalog = products.catalog();
        FlowHttpClient firstBrowser = browser();
        FlowHttpClient secondBrowser = browser();
        Long firstBuyer = register(firstBrowser, "first-quota-buyer");
        Long secondBuyer = register(secondBrowser, "second-quota-buyer");
        Long firstAddress = createAddress(firstBrowser, "First buyer street");
        Long secondAddress = createAddress(secondBrowser, "Second buyer street");
        // Add items to both carts.
        addItem(firstBrowser, catalog, 1);
        Long retainedItem = addItem(secondBrowser, catalog, 1);
        // Both buyers select a voucher with one global redemption remaining.
        Long voucher = vouchers.platformVoucher(1);
        vouchers.allocation(firstBuyer, voucher, 1);
        vouchers.allocation(secondBuyer, voucher, 1);
        applyPlatformVoucher(firstBrowser, voucher);
        applyPlatformVoucher(secondBrowser, voucher);

        // The first buyer checks out and consumes the last redemption.
        json(firstBrowser.post("/api/me/cart/checkout", checkoutRequest(firstAddress), java.util.UUID.randomUUID().toString()), 200);
        // Reject the second checkout after the global quota is exhausted.
        JsonNode rejected = json(
            secondBrowser.post("/api/me/cart/checkout", checkoutRequest(secondAddress), java.util.UUID.randomUUID().toString()),
            409
        );
        assertThat(rejected.get("path").asText()).isEqualTo("/api/me/cart/checkout");
        // Verify rollback preserves the second buyer's cart and allocation.
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM checkouts WHERE user_id=?",
                Integer.class,
                secondBuyer
            )
        ).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments", Integer.class)).isEqualTo(
            1
        );
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=?",
                Integer.class,
                secondBuyer
            )
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM cart_items WHERE id=?",
                Integer.class,
                retainedItem
            )
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(3);
        assertThat(
            json(secondBrowser.get("/api/me/cart"), 200).get("selectedCount").asInt()
        ).isEqualTo(1);

        // Remove the exhausted voucher and retry checkout.
        json(secondBrowser.delete("/api/me/cart/platform-voucher"), 200);
        json(secondBrowser.post("/api/me/cart/checkout", checkoutRequest(secondAddress), java.util.UUID.randomUUID().toString()), 200);
        // Load and pay both buyers' orders.
        Long firstOrder = json(firstBrowser.get("/api/me/orders"), 200).get("content").get(0).get("id").asLong();
        Long secondOrder = json(secondBrowser.get("/api/me/orders"), 200).get("content").get(0).get("id").asLong();
        assertThat(
            firstBrowser.post("/api/me/orders/" + firstOrder + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
        ).isEqualTo(200);
        assertThat(
            secondBrowser.post("/api/me/orders/" + secondOrder + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
        ).isEqualTo(200);

        // Verify the retry did not consume an extra voucher redemption.
        assertThat(
            json(secondBrowser.get("/api/me/cart"), 200).get("totalQuantity").asInt()
        ).isZero();
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM platform_voucher_redemptions", Integer.class)
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=?",
                Integer.class,
                firstBuyer
            )
        ).isZero();
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=?",
                Integer.class,
                secondBuyer
            )
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(10);
        assertThat(
            jdbc.queryForObject(
                "SELECT reserved_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(4);
    }

    @Test
    void checkoutOwnership_shouldRejectForeignAddressAndOrderAccessWithoutConsumingOwnersStock()
        throws Exception {
        // Register two buyers with separate addresses and carts.
        ProductFixtures.Catalog catalog = products.catalog();
        FlowHttpClient ownerBrowser = browser();
        FlowHttpClient otherBrowser = browser();
        Long owner = register(ownerBrowser, "order-owner");
        register(otherBrowser, "other-order-user");
        Long ownAddress = createAddress(ownerBrowser, "Owner street");
        Long foreignAddress = createAddress(otherBrowser, "Other user street");
        addItem(ownerBrowser, catalog, 2);
        addItem(otherBrowser, catalog, 1);

        // Reject checkout using another user's address.
        assertThat(
            ownerBrowser.post("/api/me/cart/checkout", checkoutRequest(foreignAddress), java.util.UUID.randomUUID().toString()).statusCode()
        ).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM checkouts", Integer.class)).isZero();
        assertThat(
            json(ownerBrowser.get("/api/me/cart"), 200).get("totalQuantity").asInt()
        ).isEqualTo(2);
        // Checkout using the owner's address.
        json(ownerBrowser.post("/api/me/cart/checkout", checkoutRequest(ownAddress), java.util.UUID.randomUUID().toString()), 200);
        Long order = json(ownerBrowser.get("/api/me/orders"), 200).get("content").get(0).get("id").asLong();

        // Reject reading or paying another user's order.
        assertThat(otherBrowser.get("/api/me/orders/" + order).statusCode()).isEqualTo(404);
        assertThat(
            otherBrowser.post("/api/me/orders/" + order + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
        ).isEqualTo(404);
        // Verify the rejected payment did not consume stock.
        assertThat(
            jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE order_id=?",
                String.class,
                order
            )
        ).isEqualTo("PENDING");
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(10);
        // Pay as the order owner.
        assertThat(
            ownerBrowser.post("/api/me/orders/" + order + "/pay", null, java.util.UUID.randomUUID().toString()).statusCode()
        ).isEqualTo(200);

        // Verify order/cart isolation and final stock after payment.
        assertThat(json(otherBrowser.get("/api/me/orders"), 200).get("content").isEmpty()).isTrue();
        assertThat(
            json(otherBrowser.get("/api/me/cart"), 200).get("totalQuantity").asInt()
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT user_id FROM checkouts WHERE id=(SELECT checkout_id FROM orders WHERE id=?)",
                Long.class,
                order
            )
        ).isEqualTo(owner);
        assertThat(
            jdbc.queryForObject(
                "SELECT on_hand_quantity FROM inventories WHERE product_variant_id=?",
                Integer.class,
                catalog.variantId()
            )
        ).isEqualTo(10);
    }

    private Long addItem(FlowHttpClient browser, ProductFixtures.Catalog catalog, int quantity)
        throws Exception {
        CartItemRequest request = new CartItemRequest();
        request.setProductVariantId(catalog.variantId());
        request.setQuantity(quantity);
        JsonNode cart = json(browser.post("/api/me/cart/items", request), 200);
        for (JsonNode shop : cart.get("shops")) {
            for (JsonNode item : shop.get("items")) {
                if (item.get("productVariantId").asLong() == catalog.variantId()) {
                    return item.get("id").asLong();
                }
            }
        }
        throw new AssertionError(
            "Added variant is missing from the cart response: " + catalog.variantId()
        );
    }

    private void applyPlatformVoucher(FlowHttpClient browser, Long voucher) throws Exception {
        CartPlatformVoucherRequest request = new CartPlatformVoucherRequest();
        request.setPlatformVoucherId(voucher);
        JsonNode cart = json(browser.put("/api/me/cart/platform-voucher", request), 200);
        assertThat(cart.get("platformVoucher").get("id").asLong()).isEqualTo(voucher);
    }

    private CheckoutRequest checkoutRequest(Long address) {
        return CartTestData.checkoutRequest(address);
    }
}
