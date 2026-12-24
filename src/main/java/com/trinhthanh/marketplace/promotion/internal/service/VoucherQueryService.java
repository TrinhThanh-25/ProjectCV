package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import com.trinhthanh.marketplace.promotion.internal.repository.VoucherRepository;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads of Vouchers. Their status is derived from the injected {@link Clock}. */
@Service
public class VoucherQueryService {

    private final VoucherRepository vouchers;
    private final Clock clock;

    VoucherQueryService(VoucherRepository vouchers, Clock clock) {
        this.vouchers = vouchers;
        this.clock = clock;
    }

    /** One page of Platform vouchers, newest first. */
    @Transactional(readOnly = true)
    public OffsetPage<VoucherView> listPlatform(OffsetPageRequest page) {
        Instant now = clock.instant();
        Sort newest = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        Page<VoucherView> found = vouchers.findByKind(
                        VoucherKind.PLATFORM, PageRequest.of(page.page(), page.size(), newest))
                .map(v -> VoucherView.from(v, now));
        return OffsetPage.of(found.getContent(), page, found.getTotalElements());
    }

    @Transactional(readOnly = true)
    public VoucherView platform(UUID id) {
        return vouchers.findByIdAndKind(id, VoucherKind.PLATFORM)
                .map(v -> VoucherView.from(v, clock.instant()))
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }
}
