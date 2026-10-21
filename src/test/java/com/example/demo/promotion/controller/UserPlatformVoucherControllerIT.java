package com.example.demo.promotion.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.user.enums.PermissionName;
import org.junit.jupiter.api.Test;

class UserPlatformVoucherControllerIT extends ApiIntegrationSupport {

    @Test
    void getPlatformVouchers_shouldReturnOnlyOwnedPositiveAllocations() throws Exception {
        Long other = users.user();
        Long user = identities.user(PermissionName.PLATFORM_VOUCHER_READ);
        Long available = vouchers.platformVoucher(null);
        Long consumed = vouchers.platformVoucher(null);
        Long foreign = vouchers.platformVoucher(null);
        vouchers.allocation(user, available, 2);
        vouchers.allocation(user, consumed, 0);
        vouchers.allocation(other, foreign, 3);

        mvc.perform(get("/api/me/platform-vouchers").cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(available))
            .andExpect(jsonPath("$[0].quantity").value(2));
    }

    @Test
    void getPlatformVoucher_shouldIncludeUsersQuantityAndAvailability() throws Exception {
        Long user = identities.user(PermissionName.PLATFORM_VOUCHER_READ);
        Long voucher = vouchers.platformVoucher(null);
        vouchers.allocation(user, voucher, 3);

        mvc.perform(get("/api/me/platform-vouchers/{id}", voucher).cookie(accessToken(user)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.quantity").value(3))
            .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void getPlatformVoucher_shouldReturnNotFound_whenAllocationBelongsToAnotherUser()
        throws Exception {
        Long owner = users.user();
        Long user = identities.user(PermissionName.PLATFORM_VOUCHER_READ);
        Long voucher = vouchers.platformVoucher(null);
        vouchers.allocation(owner, voucher, 1);

        mvc.perform(
            get("/api/me/platform-vouchers/{id}", voucher).cookie(accessToken(user))
        ).andExpect(status().isNotFound());
    }

    @Test
    void getPlatformVouchers_shouldReturnForbidden_whenPermissionIsMissing() throws Exception {
        Long user = identities.user();

        mvc.perform(get("/api/me/platform-vouchers").cookie(accessToken(user))).andExpect(
            status().isForbidden()
        );
    }
}
