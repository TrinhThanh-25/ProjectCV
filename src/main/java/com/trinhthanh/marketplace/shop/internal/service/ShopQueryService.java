package com.trinhthanh.marketplace.shop.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shop.exception.ShopErrorCode;
import com.trinhthanh.marketplace.shop.internal.repository.ShopRepository;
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
}
