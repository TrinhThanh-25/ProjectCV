package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.internal.integration.ImageSize;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.util.UUID;

/** Object keys in the bucket (media-upload spec, Image rules). */
final class ImageKeys {

    private ImageKeys() {}

    /** The raw upload of an Image, private to its owner's slot. */
    static String pending(UUID ownerId, UUID imageId) {
        return "pending/" + ownerId + "/" + imageId;
    }

    /** One stored size of a confirmed Image: {@code images/{id}/{full|md|sm}.webp}. */
    static String image(UUID imageId, ImageSize size) {
        return ImageUrls.path(imageId, size.key());
    }
}
