package com.trinhthanh.marketplace.shop.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.paging.OffsetPage;
import com.trinhthanh.marketplace.shared.paging.OffsetPageRequest;
import com.trinhthanh.marketplace.shop.exception.ShopErrorCode;
import com.trinhthanh.marketplace.shop.internal.entity.Shop;
import com.trinhthanh.marketplace.shop.internal.entity.enums.ShopStatus;
import com.trinhthanh.marketplace.shop.internal.repository.ShopRepository;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads of the Seller's own Shop. */
@Service
public class ShopQueryService {

    private final ShopRepository shops;

    ShopQueryService(ShopRepository shops) {
        this.shops = shops;
    }

    /** The caller's Shop, one query. */
    @Transactional(readOnly = true)
    public ShopView ownedBy(UserId owner) {
        return shops.findByOwnerId(owner.value())
                .map(ShopView::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        ShopErrorCode.SHOP_NOT_FOUND, ShopErrorCode.SHOP_NOT_FOUND.description()));
    }

    /** One page of every Shop, newest first unless {@code ascending}. {@code name} is a part match in any case. */
    @Transactional(readOnly = true)
    public OffsetPage<ShopView> list(
            @Nullable String name, @Nullable String status, boolean ascending, OffsetPageRequest page) {
        String pattern =
                name == null ? "%" : "%" + name.toLowerCase(Locale.ROOT).replaceAll("[\\\\%_]", "\\\\$0") + "%";
        Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(
                page.page(), page.size(), Sort.by(direction, "createdAt").and(Sort.by(direction, "id")));
        Page<Shop> found = shops.search(pattern, status == null ? null : ShopStatus.valueOf(status), pageable);
        return OffsetPage.of(found.map(ShopView::from).getContent(), page, found.getTotalElements());
    }

    /** Any Shop by ID, for an Admin. */
    @Transactional(readOnly = true)
    public ShopView byId(UUID id) {
        return shops.findById(id)
                .map(ShopView::from)
                .orElseThrow(() -> new ResourceNotFoundException(ShopErrorCode.SHOP_NOT_FOUND, "No Shop has this ID."));
    }
}
