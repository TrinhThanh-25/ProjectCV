package com.trinhthanh.marketplace.shared.image;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Builds the public URLs of an Image from its ID alone: {@code {marketplace.images.public-base-url}/images/{id}/{size}.webp}
 * (ADR-0030). It is URL formatting, not business logic, so a module that cannot call {@code media} (an events-only one)
 * can still show an Image. Only the base URL differs between environments. A URL exists as soon as an ID exists:
 * accept only confirmed Images, through {@code MediaApi.requireUsable}.
 */
public final class ImageUrls {

    private final String baseUrl;

    /** Built once, from {@code marketplace.images.public-base-url}. */
    public ImageUrls(String baseUrl) {
        if (baseUrl.isBlank()) {
            throw new IllegalArgumentException("marketplace.images.public-base-url must not be blank");
        }
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    /** The response record of the Image with this ID. */
    public ImageResponse of(UUID imageId) {
        return new ImageResponse(
                imageId, new ImageResponse.Urls(url(imageId, "full"), url(imageId, "md"), url(imageId, "sm")));
    }

    /** Like {@link #of}, and null for no Image, for a record whose Image is optional (an Avatar). */
    public @Nullable ImageResponse ofNullable(@Nullable UUID imageId) {
        return imageId == null ? null : of(imageId);
    }

    private String url(UUID imageId, String size) {
        return baseUrl + "/" + path(imageId, size);
    }

    /** The storage key and URL suffix of one size of an Image: {@code images/{id}/{size}.webp}. */
    public static String path(UUID imageId, String size) {
        return "images/" + imageId + "/" + size + ".webp";
    }
}
