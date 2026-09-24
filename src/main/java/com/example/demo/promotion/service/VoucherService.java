package com.example.demo.promotion.service;

import java.util.List;

import com.example.demo.promotion.dto.request.PlatformVoucherRequest;
import com.example.demo.promotion.dto.request.ShopVoucherRequest;
import com.example.demo.promotion.dto.response.PlatformVoucherRedemptionResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherResponse;
import com.example.demo.promotion.dto.response.ShopVoucherResponse;
import com.example.demo.promotion.dto.response.ShopVoucherRedemptionResponse;
import com.example.demo.promotion.dto.response.UserPlatformVoucherResponse;

public interface VoucherService {
    List<UserPlatformVoucherResponse> getUserPlatformVouchers(Long userId);

    UserPlatformVoucherResponse getUserPlatformVoucherById(Long userId, Long allocationId);

    List<ShopVoucherResponse> getShopVouchers(Long shopId);

    ShopVoucherResponse getShopVoucherById(Long shopId, Long voucherId);

    PlatformVoucherResponse createPlatformVoucher(PlatformVoucherRequest platformVoucherRequest);

    List<PlatformVoucherResponse> getPlatformVouchers();

    PlatformVoucherResponse getPlatformVoucherById(Long voucherId);

    PlatformVoucherResponse updatePlatformVoucher(
            Long voucherId,
            PlatformVoucherRequest platformVoucherRequest);

    void deletePlatformVoucher(Long voucherId);

    List<UserPlatformVoucherResponse> getPlatformVoucherAllocations(Long voucherId);

    List<PlatformVoucherRedemptionResponse> getPlatformVoucherRedemptions(Long voucherId);

    ShopVoucherResponse createShopVoucher(Long userId, ShopVoucherRequest shopVoucherRequest);

    List<ShopVoucherResponse> getShopVouchersByOwnerId(Long userId);

    ShopVoucherResponse getShopVoucherByOwnerIdAndId(Long userId, Long voucherId);

    ShopVoucherResponse updateShopVoucher(Long userId, Long voucherId, ShopVoucherRequest shopVoucherRequest);

    void deleteShopVoucher(Long userId, Long voucherId);

    List<ShopVoucherRedemptionResponse> getShopVoucherRedemptions(Long userId, Long voucherId);
}
