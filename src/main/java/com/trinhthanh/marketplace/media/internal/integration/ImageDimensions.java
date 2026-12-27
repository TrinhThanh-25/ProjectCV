package com.trinhthanh.marketplace.media.internal.integration;

/** Width and height in pixels, as stored in the file header (before any rotation). */
public record ImageDimensions(int width, int height) {

    public long pixels() {
        return (long) width * height;
    }
}
