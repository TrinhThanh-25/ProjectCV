package com.example.demo.promotion.service;

import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import java.util.List;
import java.util.Map;

public interface ShopVoucherService {
    List<ShopVoucherSummaryResponse> getShopVouchers(Long shopId);

    ShopVoucherDetailResponse getShopVoucher(Long shopId, Long voucherId);

    ShopVoucher getShopVoucherEntity(Long shopId, Long voucherId);
    Map<Long, Long> getRedemptionCounts(List<Long> voucherIds);
}
