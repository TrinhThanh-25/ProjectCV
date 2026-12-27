package com.trinhthanh.marketplace.shared.image;

import java.util.UUID;

/**
 * An Image as every module embeds it in a response: its ID and the public URL of each stored size
 * (ADR-0030).
 *
 * @param id the Image ID
 * @param urls where each size is served
 */
public record ImageResponse(UUID id, Urls urls) {

    /**
     * The public URL of each stored size. {@code full} is at most 2048 px on the long edge, {@code md} 800 px and
     * {@code sm} 320 px.
     */
    public record Urls(String full, String md, String sm) {}
}
