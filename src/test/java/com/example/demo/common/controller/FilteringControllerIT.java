package com.example.demo.common.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.user.enums.PermissionName;

import org.junit.jupiter.api.Test;

class FilteringControllerIT extends ApiIntegrationSupport {
    @Test
    void globalProductFilterAndDeepEmptyPage() throws Exception {
        Long reader = identities.user();
        var a = products.catalog();
        var b = products.catalog();
        jdbc.update("update product_variants set selling_price=100 where id=?", a.variantId());
        jdbc.update("update product_variants set selling_price=300 where id=?", b.variantId());
        mvc.perform(
                        get("/api/products?minPrice=200&inStock=true&sort=price,desc&size=1")
                                .cookie(accessToken(reader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(b.productId()));
        mvc.perform(get("/api/products?page=2147483647&size=100").cookie(accessToken(reader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void reviewStatsStayWholeAndMismatchReturnsFieldError() throws Exception {
        Long reader = identities.user();
        var a = products.catalog();
        var b = products.catalog();
        reviews.review(orders.purchase(users.user(), a, OrderStatus.COMPLETED), 5);
        mvc.perform(
                        get("/api/products/"
                                        + a.productId()
                                        + "/reviews?rating=1&rating=5&hasImages=true&sort=rating,desc")
                                .cookie(accessToken(reader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].variantId").value(a.variantId()));
        mvc.perform(
                        get("/api/products/" + a.productId() + "/reviews/statistics")
                                .cookie(accessToken(reader)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.ratingCounts.5").value(1));
        mvc.perform(
                        get("/api/products/"
                                        + a.productId()
                                        + "/reviews?variantId="
                                        + b.variantId())
                                .cookie(accessToken(reader)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.variantId").exists());
    }

    @Test
    void tabsAndCountsRespectCurrentUser() throws Exception {
        Long user = identities.user(PermissionName.ORDER_MANAGE);
        var a = products.catalog();
        orders.purchase(user, a, OrderStatus.COMPLETED);
        orders.purchase(users.user(), a, OrderStatus.COMPLETED);
        mvc.perform(get("/api/me/orders?tab=COMPLETED").cookie(accessToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/me/orders/tab-counts").cookie(accessToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ALL").value(1))
                .andExpect(jsonPath("$.COMPLETED").value(1));
    }

    @Test
    void wishlistAvailabilityAndDeferredSearch() throws Exception {
        Long user = identities.user(PermissionName.WISHLIST_MANAGE);
        var a = products.catalog();
        engagement.wishlist(user, a.productId(), java.time.Instant.now());
        jdbc.update(
                "update inventories set reserved_quantity=on_hand_quantity where"
                        + " product_variant_id=?",
                a.variantId());
        mvc.perform(get("/api/me/wishlist").cookie(accessToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].purchasable").value(false))
                .andExpect(jsonPath("$.content[0].unavailabilityReasons[0]").value("OUT_OF_STOCK"));
        mvc.perform(get("/api/me/wishlist?keyword=x").cookie(accessToken(user)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cartSavingsAndOrdinaryVoucherResponses() throws Exception {
        Long user = identities.user(PermissionName.PLATFORM_VOUCHER_READ);
        var a = products.catalog();
        Long cart = carts.cart(user);
        carts.item(cart, a.variantId(), 2, true);
        Long voucher = vouchers.platformVoucher(null);
        vouchers.allocation(user, voucher, 1);
        mvc.perform(get("/api/platform-vouchers?sort=savings,desc").cookie(accessToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].cartEvaluation.applicable").value(true))
                .andExpect(jsonPath("$.content[0].cartEvaluation.savings").value(20))
                .andExpect(jsonPath("$.content[0].cartEvaluation.currency").value("VND"));
        mvc.perform(get("/api/me/platform-vouchers?sort=savings,desc").cookie(accessToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(voucher))
                .andExpect(jsonPath("$.content[0].cartEvaluation.savings").value(20));
        mvc.perform(get("/api/platform-vouchers").cookie(accessToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].cartEvaluation").doesNotExist());
        mvc.perform(
                        get("/api/platform-vouchers?sort=savings,desc&sort=id,asc")
                                .cookie(accessToken(user)))
                .andExpect(status().isBadRequest());
    }
}
