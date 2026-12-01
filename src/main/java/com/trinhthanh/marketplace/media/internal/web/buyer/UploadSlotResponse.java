package com.trinhthanh.marketplace.media.internal.web.buyer;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * An upload slot. PUT the file to {@code uploadUrl} with exactly {@code requiredHeaders}, then Confirm the Image.
 * {@code uploadUrl} grants upload rights, so this record never prints it.
 */
public record UploadSlotResponse(
        UUID imageId, String uploadUrl, Map<String, String> requiredHeaders, Instant expiresAt) {

    public UploadSlotResponse {
        requiredHeaders = Map.copyOf(requiredHeaders);
    }

    @Override
    public String toString() {
        return "UploadSlotResponse[imageId=" + imageId + "]";
    }
}
