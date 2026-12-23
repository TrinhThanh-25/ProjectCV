package com.trinhthanh.marketplace.shop.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.api.MediaApi;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.text.Slugs;
import com.trinhthanh.marketplace.shop.event.ShopChangedEvent;
import com.trinhthanh.marketplace.shop.exception.ShopErrorCode;
import com.trinhthanh.marketplace.shop.internal.entity.Shop;
import com.trinhthanh.marketplace.shop.internal.repository.ShopRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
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
    private final IdempotencyApi idempotency;
    private final ApplicationEventPublisher publisher;

    ShopWriter(ShopRepository shops, MediaApi media, IdempotencyApi idempotency, ApplicationEventPublisher publisher) {
        this.shops = shops;
        this.media = media;
        this.idempotency = idempotency;
        this.publisher = publisher;
    }

    /**
     * With a {@code key}, a retry answers the first Shop: the key is claimed in this transaction, so a violation rolls
     * it back with the insert and the service can query and retry in a fresh one (transactions.md).
     */
    @Transactional
    ShopView insert(UserId owner, ShopDetails details, @Nullable IdempotentRequest key) {
        if (key == null) {
            return insert(owner, details);
        }
        return idempotency.execute(
                IdempotencyApi.scope(owner.value(), "shop-create"), key, ShopView.class, () -> insert(owner, details));
    }

    private ShopView insert(UserId owner, ShopDetails details) {
        requireUsable(owner, details);
        String base = Slugs.base(details.name(), "shop");
        String slug = Slugs.lowestFree(base, shops.slugsOfBase(base));
        // Flush now so a unique violation happens here, inside the attempt, and not at commit.
        Shop shop = shops.saveAndFlush(Shop.create(
                owner.value(),
                details.name(),
                slug,
                details.description(),
                details.addressLine(),
                details.logoImageId(),
                details.bannerImageId()));
        publish(shop);
        return ShopView.from(shop);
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
        shops.saveAndFlush(shop);
        publish(shop);
        return shop;
    }

    @Transactional
    Shop setActive(UserId owner, boolean active) {
        Shop shop = shops.findLockedByOwnerId(owner.value()).orElseThrow(ShopWriter::notFound);
        if (shop.isActive() != active) {
            shop.setActive(active);
            shops.saveAndFlush(shop);
            publish(shop);
            log.info("Shop {} is now {} (owner {})", shop.getId(), shop.getStatus(), owner.value());
        }
        return shop;
    }

    /** The Shop's snapshot, in the write's transaction, after the flush that gave it its new version. */
    private void publish(Shop shop) {
        publisher.publishEvent(new ShopChangedEvent(
                shop.getId(),
                shop.getVersion(),
                shop.getSlug(),
                shop.getName(),
                shop.getDescription(),
                shop.getAddressLine(),
                shop.getLogoImageId(),
                shop.getBannerImageId(),
                shop.getStatus().name(),
                shop.getCreatedAt()));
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
        return new ResourceNotFoundException(ShopErrorCode.SHOP_NOT_FOUND);
    }
}
