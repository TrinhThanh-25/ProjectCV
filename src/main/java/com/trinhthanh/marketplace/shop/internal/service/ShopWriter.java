package com.trinhthanh.marketplace.shop.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.shop.internal.entity.Shop;
import com.trinhthanh.marketplace.shop.internal.repository.ShopRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One attempt to insert a Shop, in one transaction. A unique violation rolls it back and surfaces to
 * {@link ShopService}, which decides what it means and whether to try again.
 */
@Service
class ShopWriter {

    private final ShopRepository shops;
    private final MediaApi media;

    ShopWriter(ShopRepository shops, MediaApi media) {
        this.shops = shops;
        this.media = media;
    }

    @Transactional
    Shop insert(UserId owner, ShopDetails details) {
        Set<UUID> images = new HashSet<>();
        if (details.logoImageId() != null) {
            images.add(details.logoImageId());
        }
        if (details.bannerImageId() != null) {
            images.add(details.bannerImageId());
        }
        media.requireUsable(images, owner.value());
        String base = ShopSlugs.base(details.name());
        String slug = ShopSlugs.lowestFree(base, shops.slugsOfBase(base));
        // Flush now so a unique violation happens here, inside the attempt, and not at commit.
        return shops.saveAndFlush(Shop.create(
                owner.value(),
                details.name(),
                slug,
                details.description(),
                details.addressLine(),
                details.logoImageId(),
                details.bannerImageId()));
    }
}
