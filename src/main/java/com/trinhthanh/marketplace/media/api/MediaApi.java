package com.trinhthanh.marketplace.media.api;

import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import java.util.Set;
import java.util.UUID;

/** What other modules may ask of {@code media} synchronously. */
public interface MediaApi {

    /**
     * Checks, in one call, that every ID is a confirmed Image owned by {@code ownerId}, before the caller attaches
     * them. An empty set passes.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with {@link MediaErrorCode#MEDIA_IMAGE_NOT_USABLE}
     *     if any ID is unknown, owned by someone else or still PENDING. It never says which ID or why.
     */
    void requireUsable(Set<UUID> imageIds, UUID ownerId);
}
