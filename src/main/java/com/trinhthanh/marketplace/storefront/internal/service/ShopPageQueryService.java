package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.storefront.exception.StorefrontErrorCode;
import com.trinhthanh.marketplace.storefront.internal.repository.ShopPageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The Shop page. An unknown Slug and a Shop that is not visible answer the same 404. */
@Service
public class ShopPageQueryService {

    private final ShopPageRepository pages;

    ShopPageQueryService(ShopPageRepository pages) {
        this.pages = pages;
    }

    /** A Shop is visible when it is {@code ACTIVE} and has at least one {@code ACTIVE} Product (CONTEXT.md: Shop). */
    @Transactional(readOnly = true)
    public ShopPageView bySlug(String slug) {
        return pages.activeBySlug(slug)
                .filter(shop -> shop.activeProductCount() > 0)
                .map(s -> new ShopPageView(
                        s.id(),
                        s.slug(),
                        s.name(),
                        s.description(),
                        s.addressLine(),
                        s.logoImageId(),
                        s.bannerImageId(),
                        s.joinedAt(),
                        s.activeProductCount(),
                        s.followerCount(),
                        s.rating(),
                        s.reviewCount()))
                .orElseThrow(() -> new ResourceNotFoundException(StorefrontErrorCode.STOREFRONT_SHOP_NOT_FOUND));
    }
}
