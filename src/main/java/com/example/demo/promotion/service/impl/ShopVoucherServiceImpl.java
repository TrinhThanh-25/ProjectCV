package com.example.demo.promotion.service.impl;

import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.repository.ShopVoucherRepository;
import com.example.demo.promotion.repository.VoucherUsageCount;
import com.example.demo.promotion.service.ShopVoucherService;
import com.example.demo.promotion.util.VoucherUtils;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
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
public class ShopVoucherServiceImpl implements ShopVoucherService {

    @PersistenceContext
    private EntityManager entityManager;

    private final ShopVoucherRepository repository;
    private final ShopVoucherConverter converter;
    private final ShopService shopService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.example.demo.promotion.repository.query.VoucherQueryRepository voucherQueries;

    @Override
    @Transactional(readOnly = true)
    public com.example.demo.common.response.PageResponse<
                    com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse>
            getFilteredVouchers(
                    Long userId,
                    Long shopId,
                    Pageable pageable,
                    com.example.demo.promotion.dto.request.VoucherFilter filter) {
        shopService.getShopEntity(shopId);
        var page=voucherQueries.page(filter,pageable,userId,shopId,false);
        var ids=page.stream().map(com.example.demo.promotion.repository.query.VoucherQueryRepository.Row::id).toList();
        var counts=getRedemptionCounts(ids);
        var result=new java.util.ArrayList<com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse>();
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
    public ShopVoucher getShopVoucherEntityForUpdate(Long shopId, Long voucherId) {
        ShopVoucher voucher = repository
            .findForUpdateByIdAndShopId(voucherId, shopId)
            .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found or expired"));
        entityManager.refresh(voucher);
        if (
            voucher.getShop().getShopStatus() != ShopStatus.ACTIVE ||
            !isRetrievableVoucher(voucher, Instant.now())
        ) {
            throw new ResourceNotFoundException("Shop voucher not found or expired");
        }
        return voucher;
    }

    @Override
    @Transactional(readOnly = true)
    public ShopVoucher getShopVoucherEntity(Long shopId, Long voucherId) {
        Instant now = Instant.now();
        ShopVoucher voucher = repository
            .findByIdAndShopIdAndShopShopStatus(voucherId, shopId, ShopStatus.ACTIVE)
            .filter(candidate -> isRetrievableVoucher(candidate, now))
            .orElseThrow(() -> new ResourceNotFoundException("Shop voucher not found or expired"));
        return voucher;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ShopVoucherSummaryResponse> getShopVouchers(Long shopId, Pageable pageable) {
        shopService.getShopEntity(shopId);
        Instant now = Instant.now();
        Page<ShopVoucher> vouchers = repository.findRetrievableByShopId(shopId, ShopStatus.ACTIVE, now, pageable);
        Map<Long, Long> counts = getRedemptionCounts(
            vouchers.stream().map(ShopVoucher::getId).toList()
        );
        return PageConverter.toResponse(vouchers, converter.toSummaryResponseList(vouchers.getContent(), counts));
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

    private boolean isRetrievableVoucher(ShopVoucher voucher, Instant now) {
        return (
            VoucherUtils.isNotExpired(voucher.getValidUntil(), now) &&
            VoucherUtils.hasRemainingUsage(voucher.getUsageLimit(), 0)
        );
    }
}
