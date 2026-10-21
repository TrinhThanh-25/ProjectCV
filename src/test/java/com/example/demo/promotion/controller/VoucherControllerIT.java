package com.example.demo.promotion.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class VoucherControllerIT extends ApiIntegrationSupport {

    @Test
    void getPlatformVouchers_shouldExcludeExpiredVouchers() throws Exception {
        Long active = vouchers.platformVoucher(null);
        Long expired = vouchers.platformVoucher(10);
        Long user = identities.user();
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            LocalDateTime.of(2000, 1, 1, 0, 0),
            expired
        );

        mvc.perform(get("/api/platform-vouchers").cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(active))
            .andExpect(jsonPath("$[0].available").value(true));
    }

    @Test
    void getPlatformVoucher_shouldReflectPersistedGlobalUsage() throws Exception {
        Long voucher = vouchers.platformVoucher(1);
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        vouchers.platformRedemption(purchase.checkoutId(), voucher);

        mvc.perform(
            get("/api/platform-vouchers/{id}", voucher).cookie(accessToken(purchase.userId()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(voucher))
            .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void getPlatformVoucher_shouldReturnNotFound_whenVoucherDoesNotExist() throws Exception {
        Long user = identities.user();

        mvc.perform(get("/api/platform-vouchers/-1").cookie(accessToken(user))).andExpect(
            status().isNotFound()
        );
    }
}
