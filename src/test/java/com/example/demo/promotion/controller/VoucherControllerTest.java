package com.example.demo.promotion.controller;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.common.PaginationTestData.pageResponse;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.service.PlatformVoucherService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(VoucherController.class)
class VoucherControllerTest extends ControllerTestSupport {

    @MockitoBean
    PlatformVoucherService platformVoucherService;

    @Test
    void getPlatformVouchers_shouldReturnOkWithVoucherList() throws Exception {
        PlatformVoucherSummaryResponse summary = new PlatformVoucherSummaryResponse();
        summary.setId(7L);
        when(platformVoucherService.getPlatformVouchers(pageable())).thenReturn(pageResponse(List.of(summary)));
        mvc.perform(get("/api/platform-vouchers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(7));
    }

    @Test
    void getPlatformVoucher_shouldReturnOkWithVoucherDetail() throws Exception {
        PlatformVoucherDetailResponse detail = new PlatformVoucherDetailResponse();
        detail.setId(7L);
        when(platformVoucherService.getPlatformVoucher(7L)).thenReturn(detail);
        mvc.perform(get("/api/platform-vouchers/7"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void getPlatformVoucher_shouldReturnNotFound_whenVoucherDoesNotExist() throws Exception {
        when(platformVoucherService.getPlatformVoucher(7L)).thenThrow(
            new ResourceNotFoundException("Voucher")
        );
        mvc.perform(get("/api/platform-vouchers/7"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Voucher"));
    }

    @Test
    void getPlatformVoucher_shouldReturnBadRequest_whenVoucherIdIsMalformed() throws Exception {
        mvc.perform(get("/api/platform-vouchers/bad")).andExpect(status().isBadRequest());

        verifyNoInteractions(platformVoucherService);
    }
}
