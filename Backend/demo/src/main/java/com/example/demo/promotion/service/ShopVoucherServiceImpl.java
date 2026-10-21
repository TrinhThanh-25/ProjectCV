package com.example.demo.promotion.service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.repository.ShopVoucherRepository;
import com.example.demo.promotion.repository.VoucherUsageCount;
import com.example.demo.promotion.util.VoucherUtils;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShopVoucherServiceImpl implements ShopVoucherService {

    private final ShopVoucherRepository repository;
    private final ShopVoucherConverter converter;
    private final ShopService shopService;

    @Override
    @Transactional(readOnly = true)
    public ShopVoucher getShopVoucherEntity(Long shopId, Long voucherId) {
        LocalDateTime now = LocalDateTime.now();
        ShopVoucher voucher = repository
            .findByIdAndShopIdAndShopShopStatus(voucherId, shopId, ShopStatus.ACTIVE)
            .filter(candidate -> isRetrievableVoucher(candidate, now))
            .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found or expired"));
        return voucher;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopVoucherSummaryResponse> getShopVouchers(Long shopId) {
        shopService.getShopEntity(shopId);
        LocalDateTime now = LocalDateTime.now();
        List<ShopVoucher> vouchers = repository
            .findByShopIdAndShopShopStatus(shopId, ShopStatus.ACTIVE)
            .stream()
            .filter(voucher -> isRetrievableVoucher(voucher, now))
            .toList();
        Map<Long, Long> counts = getRedemptionCounts(
            vouchers.stream().map(ShopVoucher::getId).toList()
        );
        return converter.toSummaryResponseList(vouchers, counts);
    }

    @Override
    @Transactional(readOnly = true)
    public ShopVoucherDetailResponse getShopVoucher(Long shopId, Long voucherId) {
        ShopVoucher voucher = getShopVoucherEntity(shopId, voucherId);
        return converter.toDetailResponse(
            voucher,
            getRedemptionCounts(List.of(voucherId)).getOrDefault(voucherId, 0L)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> getRedemptionCounts(List<Long> voucherIds) {
        if (voucherIds.isEmpty()) {
            return Map.of();
        }
        return repository
            .countRedemptionsByVoucherIds(voucherIds)
            .stream()
            .collect(
                Collectors.toMap(VoucherUsageCount::getVoucherId, VoucherUsageCount::getUsedCount)
            );
    }

    private boolean isRetrievableVoucher(ShopVoucher voucher, LocalDateTime now) {
        return (
            VoucherUtils.isNotExpired(voucher.getValidUntil(), now) &&
            VoucherUtils.hasRemainingUsage(voucher.getUsageLimit(), 0)
        );
    }
}
