package com.trinhthanh.marketplace.media.internal.integration;

/** One stored size of an Image. The bound is on the long edge, in pixels, and an image is never upscaled. */
public enum ImageSize {
    FULL("full", 2048),
    MD("md", 800),
    SM("sm", 320);

    private final String key;
    private final int maxLongEdge;

    ImageSize(String key, int maxLongEdge) {
        this.key = key;
        this.maxLongEdge = maxLongEdge;
    }

    /** The name used in the object key and the public URL: {@code full}, {@code md} or {@code sm}. */
    public String key() {
        return key;
    }

    public int maxLongEdge() {
        return maxLongEdge;
    }
}
