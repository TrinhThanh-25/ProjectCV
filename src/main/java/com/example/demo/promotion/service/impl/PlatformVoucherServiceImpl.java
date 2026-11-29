package com.example.demo.promotion.service.impl;

import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.repository.PlatformVoucherRepository;
import com.example.demo.promotion.repository.VoucherUsageCount;
import com.example.demo.promotion.service.PlatformVoucherService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlatformVoucherServiceImpl implements PlatformVoucherService {

    @PersistenceContext
    private EntityManager entityManager;

    private final PlatformVoucherRepository repository;
    private final PlatformVoucherConverter converter;

    @org.springframework.beans.factory.annotation.Autowired
    private com.example.demo.promotion.repository.query.VoucherQueryRepository voucherQueries;

    @Override
    @Transactional(readOnly = true)
    public com.example.demo.common.response.PageResponse<
                    com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>
            getFilteredVouchers(
                    Long userId,
                    Long shopId,
                    Pageable pageable,
                    com.example.demo.promotion.dto.request.VoucherFilter filter) {

        var page=voucherQueries.page(filter,pageable,userId,shopId,false);
        var ids=page.stream().map(com.example.demo.promotion.repository.query.VoucherQueryRepository.Row::id).toList();
        var counts=getRedemptionCounts(ids);
        var result=new java.util.ArrayList<com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse>();
        var entities=repository.findAllById(ids).stream().collect(java.util.stream.Collectors.toMap(e->e.getId(),e->e));
        for (var row : page) {
            var entity = entities.get(row.id());
            var response = converter.toSummaryResponse(entity, counts.getOrDefault(row.id(), 0L));
            if (row.savings() != null) {
                response.setAvailable(true);
                response.setCartEvaluation(
                        new com.example.demo.promotion.dto.response.CartEvaluationResponse(
                                true, row.savings(), "VND"));
            }
            result.add(response);
        }
        return PageConverter.toResponse(page,result);
    }

    @Override
    @Transactional
    public PlatformVoucher getPlatformVoucherEntityForUpdate(Long voucherId) {
        PlatformVoucher voucher = repository
            .findForUpdateById(voucherId)
            .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
        entityManager.refresh(voucher);
        return voucher;
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformVoucher getPlatformVoucherEntity(Long voucherId) {
        return repository
            .findById(voucherId)
            .orElseThrow(() -> new ResourceNotFoundException("Platform voucher not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PlatformVoucherSummaryResponse> getPlatformVouchers(Pageable pageable) {
        Page<PlatformVoucher> vouchers =
            repository.findByValidUntilIsNullOrValidUntilGreaterThan(Instant.now(), pageable);
        Map<Long, Long> counts = getRedemptionCounts(
            vouchers.stream().map(PlatformVoucher::getId).toList()
        );
        return PageConverter.toResponse(vouchers, converter.toSummaryResponseList(vouchers.getContent(), counts));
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
