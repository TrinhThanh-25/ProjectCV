package com.example.demo.promotion.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;

public interface ShopVoucherService {
    com.example.demo.common.response.PageResponse<com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse> getFilteredVouchers(Long userId, Long shopId, org.springframework.data.domain.Pageable pageable, com.example.demo.promotion.dto.request.VoucherFilter filter);

    ShopVoucher getShopVoucherEntityForUpdate(Long shopId, Long voucherId);

    PageResponse<ShopVoucherSummaryResponse> getShopVouchers(Long shopId, Pageable pageable);

    ShopVoucherDetailResponse getShopVoucher(Long shopId, Long voucherId);

    ShopVoucher getShopVoucherEntity(Long shopId, Long voucherId);
    Map<Long, Long> getRedemptionCounts(List<Long> voucherIds);
}
