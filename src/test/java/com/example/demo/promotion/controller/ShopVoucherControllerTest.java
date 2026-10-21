package com.example.demo.promotion.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.service.ShopVoucherService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(ShopVoucherController.class)
class ShopVoucherControllerTest extends ControllerTestSupport {

    @MockitoBean
    ShopVoucherService shopVoucherService;

    @Test
    void getShopVouchers_shouldReturnOkWithVoucherList() throws Exception {
        ShopVoucherSummaryResponse summary = new ShopVoucherSummaryResponse();
        summary.setId(8L);
        when(shopVoucherService.getShopVouchers(2L)).thenReturn(List.of(summary));
        mvc.perform(get("/api/shops/2/vouchers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(8));
    }

    @Test
    void getShopVoucher_shouldReturnOkWithVoucherDetail() throws Exception {
        ShopVoucherDetailResponse detail = new ShopVoucherDetailResponse();
        detail.setId(8L);
        when(shopVoucherService.getShopVoucher(2L, 8L)).thenReturn(detail);
        mvc.perform(get("/api/shops/2/vouchers/8"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(8));
    }

    @Test
    void getShopVoucher_shouldReturnNotFound_whenVoucherDoesNotExist() throws Exception {
        when(shopVoucherService.getShopVoucher(2L, 8L)).thenThrow(
            new ResourceNotFoundException("Voucher")
        );
        mvc.perform(get("/api/shops/2/vouchers/8"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Voucher"));
    }

    @Test
    void getShopVoucher_shouldReturnBadRequest_whenVoucherIdIsMalformed() throws Exception {
        mvc.perform(get("/api/shops/2/vouchers/bad")).andExpect(status().isBadRequest());

        verifyNoInteractions(shopVoucherService);
    }
}
