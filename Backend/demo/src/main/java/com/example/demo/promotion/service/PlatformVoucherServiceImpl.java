package com.example.demo.promotion.service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.repository.PlatformVoucherRepository;
import com.example.demo.promotion.repository.VoucherUsageCount;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlatformVoucherServiceImpl implements PlatformVoucherService {

    private final PlatformVoucherRepository repository;
    private final PlatformVoucherConverter converter;

    @Override
    @Transactional(readOnly = true)
    public PlatformVoucher getPlatformVoucherEntity(Long voucherId) {
        return repository
            .findById(voucherId)
            .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlatformVoucherSummaryResponse> getPlatformVouchers() {
        List<PlatformVoucher> vouchers =
            repository.findByValidUntilIsNullOrValidUntilGreaterThanEqual(LocalDateTime.now());
        Map<Long, Long> counts = getRedemptionCounts(
            vouchers.stream().map(PlatformVoucher::getId).toList()
        );
        return converter.toSummaryResponseList(vouchers, counts);
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformVoucherDetailResponse getPlatformVoucher(Long voucherId) {
        PlatformVoucher voucher = getPlatformVoucherEntity(voucherId);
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
}
