package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import com.trinhthanh.marketplace.promotion.internal.repository.VoucherRepository;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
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
    private final ShopApi shops;

    VoucherQueryService(VoucherRepository vouchers, Clock clock, ShopApi shops) {
        this.vouchers = vouchers;
        this.clock = clock;
        this.shops = shops;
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

    /** One page of the Seller's own Shop vouchers, newest first. */
    @Transactional(readOnly = true)
    public OffsetPage<VoucherView> listShop(UserId seller, OffsetPageRequest page) {
        Instant now = clock.instant();
        Sort newest = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        Page<VoucherView> found = vouchers.findByShopId(
                        shops.sellerShop(seller).id().value(), PageRequest.of(page.page(), page.size(), newest))
                .map(v -> VoucherView.from(v, now));
        return OffsetPage.of(found.getContent(), page, found.getTotalElements());
    }

    /** A voucher of another Shop is as absent as an unknown ID. */
    @Transactional(readOnly = true)
    public VoucherView shop(UserId seller, UUID id) {
        return vouchers.findByIdAndShopId(id, shops.sellerShop(seller).id().value())
                .map(v -> VoucherView.from(v, clock.instant()))
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }
}
