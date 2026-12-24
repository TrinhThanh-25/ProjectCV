package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import com.trinhthanh.marketplace.promotion.internal.repository.VoucherRepository;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.KeysetPage;
import com.trinhthanh.marketplace.shared.paging.KeysetPageRequest;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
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

    /** One keyset page of the global Platform vouchers, soonest-ending first. The cursor has already been checked. */
    @Transactional(readOnly = true)
    public KeysetPage<VoucherView> listGlobal(boolean upcoming, KeysetPageRequest page) {
        Instant now = clock.instant();
        VoucherCursor after = after(page);
        return feed(
                vouchers.globalFeed(now, upcoming, after.until(), after.id(), Limit.of(page.size() + 1)), page, now);
    }

    /** As {@link #listGlobal}, for the vouchers of the {@code ACTIVE} Shop with this Slug. */
    @Transactional(readOnly = true)
    public KeysetPage<VoucherView> listOfShop(String slug, boolean upcoming, KeysetPageRequest page) {
        Instant now = clock.instant();
        VoucherCursor after = after(page);
        UUID shopId = shops.publicShop(slug).value();
        return feed(
                vouchers.shopFeed(shopId, now, upcoming, after.until(), after.id(), Limit.of(page.size() + 1)),
                page,
                now);
    }

    private static VoucherCursor after(KeysetPageRequest page) {
        return page.cursor() == null ? VoucherCursor.START : VoucherCursor.decode(page.cursor());
    }

    /** {@code rows} holds one row more than the page when another page follows. */
    private static KeysetPage<VoucherView> feed(List<Voucher> rows, KeysetPageRequest page, Instant now) {
        boolean more = rows.size() > page.size();
        List<Voucher> shown = more ? rows.subList(0, page.size()) : rows;
        @Nullable String next = more
                ? new VoucherCursor(
                                shown.getLast().getValidUntil(), shown.getLast().getId())
                        .encode()
                : null;
        return new KeysetPage<>(
                shown.stream().map(v -> VoucherView.from(v, now)).toList(), next);
    }

    /** The User's Voucher wallet, soonest-ending first, in one query. */
    @Transactional(readOnly = true)
    public List<VoucherView> wallet(UserId user) {
        Instant now = clock.instant();
        return vouchers.wallet(user.value(), now).stream()
                .map(v -> VoucherView.from(v, now))
                .toList();
    }

    /** A voucher of another Shop is as absent as an unknown ID. */
    @Transactional(readOnly = true)
    public VoucherView shop(UserId seller, UUID id) {
        return vouchers.findByIdAndShopId(id, shops.sellerShop(seller).id().value())
                .map(v -> VoucherView.from(v, clock.instant()))
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }
}
