package com.trinhthanh.marketplace.review.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.platform.api.NamedLimitApi;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import com.trinhthanh.marketplace.review.exception.ReviewErrorCode;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Writing a Review. Not transactional itself: the attempt is one transaction in {@link ReviewWriter}, so the unique
 * violation of the race loser can be answered here, outside it. The constraint name decides the answer (concurrency.md:
 * the database decides, never an earlier read).
 */
@Service
public class ReviewService {

    /** The entry of {@code marketplace.rate-limit.limits} that holds the per-User create limit. */
    static final String CREATE_LIMIT = "review-create";

    private final ReviewWriter writer;
    private final NamedLimitApi createLimit;

    ReviewService(ReviewWriter writer, RateLimitApi rateLimits) {
        this.writer = writer;
        this.createLimit = rateLimits.limit(CREATE_LIMIT);
    }

    /**
     * Creates the caller's Review of one Order item.
     *
     * @throws DomainException with {@code RATE_LIMITED} (taken first, before the key, so a replay counts too),
     *     {@code REVIEW_ORDER_ITEM_NOT_FOUND}, {@code REVIEW_ALREADY_EXISTS},
     *     {@code REVIEW_WINDOW_CLOSED}, {@code REVIEW_IMAGE_INVALID} or {@code IDEMPOTENCY_KEY_PAYLOAD_MISMATCH}
     */
    public ReviewView create(UserId buyer, UUID orderItemId, ReviewDetails details, IdempotentRequest key) {
        createLimit.take(buyer.value().toString());
        try {
            return writer.create(buyer, orderItemId, details, key);
        } catch (DataIntegrityViolationException ex) {
            if (violated(ex, "uk_reviews_order_item_id")) {
                throw new DomainException(ReviewErrorCode.REVIEW_ALREADY_EXISTS);
            }
            throw ex;
        }
    }

    /**
     * Replaces the caller's Review whole.
     *
     * @throws DomainException with {@code REVIEW_NOT_FOUND}, {@code REVIEW_WINDOW_CLOSED} or {@code REVIEW_IMAGE_INVALID}
     */
    public ReviewView edit(UserId buyer, UUID reviewId, ReviewDetails details) {
        return writer.edit(buyer, reviewId, details);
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
