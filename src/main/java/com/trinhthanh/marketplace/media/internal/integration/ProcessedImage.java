package com.trinhthanh.marketplace.media.internal.integration;

import java.util.Map;

/** The WebP bytes of every {@link ImageSize}. */
public record ProcessedImage(Map<ImageSize, byte[]> webp) {

    public ProcessedImage {
        webp = Map.copyOf(webp);
    }

    /** The WebP bytes of one size. Every size is always present. */
    public byte[] bytes(ImageSize size) {
        byte[] bytes = webp.get(size);
        if (bytes == null) {
            throw new IllegalStateException("No " + size + " variant");
        }
        return bytes;
    }
}
