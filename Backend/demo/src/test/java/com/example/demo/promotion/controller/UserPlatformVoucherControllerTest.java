package com.example.demo.promotion.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.service.UserPlatformVoucherService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(UserPlatformVoucherController.class)
class UserPlatformVoucherControllerTest extends ControllerTestSupport {

    @MockitoBean
    UserPlatformVoucherService userPlatformVoucherService;

    @Test
    void getPlatformVouchers_shouldReturnOkWithOwnedVoucherList() throws Exception {
        PlatformVoucherSummaryResponse summary = new PlatformVoucherSummaryResponse();
        summary.setId(7L);
        when(userPlatformVoucherService.getPlatformVouchers(1L)).thenReturn(List.of(summary));
        mvc.perform(get("/api/me/platform-vouchers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(7));
    }

    @Test
    void getPlatformVoucher_shouldReturnOkWithOwnedVoucherDetail() throws Exception {
        PlatformVoucherDetailResponse detail = new PlatformVoucherDetailResponse();
        detail.setId(7L);
        when(userPlatformVoucherService.getPlatformVoucher(1L, 7L)).thenReturn(detail);
        mvc.perform(get("/api/me/platform-vouchers/7"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void getPlatformVoucher_shouldReturnNotFound_whenVoucherDoesNotExist() throws Exception {
        when(userPlatformVoucherService.getPlatformVoucher(1L, 7L)).thenThrow(
            new ResourceNotFoundException("Voucher")
        );
        mvc.perform(get("/api/me/platform-vouchers/7"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Voucher"));
    }

    @Test
    void getPlatformVoucher_shouldReturnBadRequest_whenVoucherIdIsMalformed() throws Exception {
        mvc.perform(get("/api/me/platform-vouchers/bad")).andExpect(status().isBadRequest());

        verifyNoInteractions(userPlatformVoucherService);
    }
}
