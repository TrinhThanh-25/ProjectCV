package com.trinhthanh.marketplace.media.internal.service;

import java.util.UUID;

/** Object keys in the bucket (media-upload spec, Image rules). */
final class ImageKeys {

    private ImageKeys() {}

    /** The raw upload of an Image, private to its owner's slot. */
    static String pending(UUID ownerId, UUID imageId) {
        return "pending/" + ownerId + "/" + imageId;
    }
}
