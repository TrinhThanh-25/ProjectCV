package com.trinhthanh.marketplace.shop.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shop.exception.ShopErrorCode;
import com.trinhthanh.marketplace.shop.internal.repository.ShopRepository;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Creating a Shop. Not transactional itself: each attempt is one transaction in {@link ShopWriter}, so a unique
 * violation can be answered, and the slug conflict retried, in a fresh one. The constraint name decides the answer
 * (concurrency.md: the database decides, never an earlier read).
 */
@Service
public class ShopService {

    private static final Logger log = LoggerFactory.getLogger(ShopService.class);

    private final ShopWriter writer;
    private final ShopRepository shops;

    ShopService(ShopWriter writer, ShopRepository shops) {
        this.writer = writer;
        this.shops = shops;
    }

    /** Creates the caller's Shop, {@code ACTIVE}. */
    public ShopView create(UserId owner, ShopDetails details, @Nullable IdempotentRequest key) {
        try {
            return created(owner, details, key);
        } catch (DataIntegrityViolationException first) {
            if (!violated(first, "uk_shops_slug")) {
                throw answer(first, owner).orElseThrow(() -> first);
            }
            // A slug conflict: retry once, so the next lowest suffix is chosen against the winner's slug.
            try {
                return created(owner, details, key);
            } catch (DataIntegrityViolationException second) {
                throw answer(second, owner).orElseThrow(() -> second);
            }
        }
    }

    /** Replaces the caller's profile. The only unique index a rename can hit is the name's. */
    public ShopView replace(UserId owner, ShopDetails details) {
        try {
            return ShopView.from(writer.replace(owner, details));
        } catch (DataIntegrityViolationException ex) {
            if (violated(ex, "uk_shops_lower_name")) {
                throw new DomainException(ShopErrorCode.SHOP_NAME_TAKEN);
            }
            throw ex;
        }
    }

    /** Shop deactivation ({@code false}) or reactivation ({@code true}). */
    public ShopView setActive(UserId owner, boolean active) {
        return ShopView.from(writer.setActive(owner, active));
    }

    private ShopView created(UserId owner, ShopDetails details, @Nullable IdempotentRequest key) {
        ShopView view = writer.insert(owner, details, key);
        log.info("Shop {} created for owner {}", view.id(), owner.value());
        return view;
    }

    /**
     * What a unique violation means, or empty for a violation this service does not know. A violation on one of several indexes reports only the first one the database
     * checks, so an owner who already has a Shop is told so whichever index it was.
     */
    private Optional<DomainException> answer(DataIntegrityViolationException ex, UserId owner) {
        if (violated(ex, "uk_shops_owner_id") || shops.existsByOwnerId(owner.value())) {
            return Optional.of(new DomainException(ShopErrorCode.SHOP_ALREADY_EXISTS));
        }
        if (violated(ex, "uk_shops_lower_name") || violated(ex, "uk_shops_slug")) {
            return Optional.of(new DomainException(ShopErrorCode.SHOP_NAME_TAKEN));
        }
        return Optional.empty();
    }

    /** Reads the constraint name Hibernate took from the driver's error, not the message text. */
    private static boolean violated(DataIntegrityViolationException ex, String constraint) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException c) {
                return constraint.equals(c.getConstraintName());
            }
        }
        return false;
    }
}
