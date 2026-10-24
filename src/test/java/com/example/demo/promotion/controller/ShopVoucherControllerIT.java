package com.example.demo.promotion.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import org.junit.jupiter.api.Test;

class ShopVoucherControllerIT extends ApiIntegrationSupport {

    @Test
    void getShopVouchers_shouldReturnOnlyRequestedShopsVouchers() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long voucher = vouchers.shopVoucher(catalog.shopId(), null);
        vouchers.shopVoucher(products.catalog().shopId(), 10);

        mvc.perform(
            get("/api/shops/{shop}/vouchers", catalog.shopId()).cookie(
                accessToken(catalog.ownerId())
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(voucher));
    }

    @Test
    void getShopVoucher_shouldReturnDetailAndRemainingQuota() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long voucher = vouchers.shopVoucher(catalog.shopId(), 2);

        mvc.perform(
            get("/api/shops/{shop}/vouchers/{voucher}", catalog.shopId(), voucher).cookie(
                accessToken(catalog.ownerId())
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.remainingUsage").value(2))
            .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void getShopVoucher_shouldReturnNotFound_whenVoucherBelongsToDifferentShop() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();
        Long voucher = vouchers.shopVoucher(products.catalog().shopId(), 10);

        mvc.perform(
            get("/api/shops/{shop}/vouchers/{voucher}", catalog.shopId(), voucher).cookie(
                accessToken(catalog.ownerId())
            )
        ).andExpect(status().isNotFound());
    }
}
