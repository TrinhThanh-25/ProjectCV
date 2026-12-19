package com.trinhthanh.marketplace.shop.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shop.exception.ShopErrorCode;
import com.trinhthanh.marketplace.shop.internal.entity.Shop;
import com.trinhthanh.marketplace.shop.internal.repository.ShopRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One attempt to insert a Shop, in one transaction. A unique violation rolls it back and surfaces to
 * {@link ShopService}, which decides what it means and whether to try again.
 */
@Service
class ShopWriter {

    private static final Logger log = LoggerFactory.getLogger(ShopWriter.class);

    private final ShopRepository shops;
    private final MediaApi media;

    ShopWriter(ShopRepository shops, MediaApi media) {
        this.shops = shops;
        this.media = media;
    }

    @Transactional
    Shop insert(UserId owner, ShopDetails details) {
        requireUsable(owner, details);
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

    /** Replaces the owner's profile, last write wins: the row lock makes a racing write wait. The flush makes a name clash surface here. */
    @Transactional
    Shop replace(UserId owner, ShopDetails details) {
        Shop shop = shops.findLockedByOwnerId(owner.value()).orElseThrow(ShopWriter::notFound);
        requireUsable(owner, details);
        shop.replaceProfile(
                details.name(),
                details.description(),
                details.addressLine(),
                details.logoImageId(),
                details.bannerImageId());
        return shops.saveAndFlush(shop);
    }

    @Transactional
    Shop setActive(UserId owner, boolean active) {
        Shop shop = shops.findLockedByOwnerId(owner.value()).orElseThrow(ShopWriter::notFound);
        if (shop.isActive() != active) {
            shop.setActive(active);
            shops.saveAndFlush(shop);
            log.info("Shop {} is now {} (owner {})", shop.getId(), shop.getStatus(), owner.value());
        }
        return shop;
    }

    private void requireUsable(UserId owner, ShopDetails details) {
        Set<UUID> images = new HashSet<>();
        if (details.logoImageId() != null) {
            images.add(details.logoImageId());
        }
        if (details.bannerImageId() != null) {
            images.add(details.bannerImageId());
        }
        media.requireUsable(images, owner.value());
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException(ShopErrorCode.SHOP_NOT_FOUND, ShopErrorCode.SHOP_NOT_FOUND.description());
    }
}
