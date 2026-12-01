package com.trinhthanh.marketplace.media.internal.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * What a User needs to upload a picture. {@code uploadUrl} grants upload rights, so this record never prints it.
 *
 * @param imageId the new PENDING Image
 * @param uploadUrl the presigned PUT URL
 * @param requiredHeaders the exact headers the PUT must send
 * @param expiresAt when {@code uploadUrl} stops working
 */
public record UploadSlotView(UUID imageId, String uploadUrl, Map<String, String> requiredHeaders, Instant expiresAt) {

    public UploadSlotView {
        requiredHeaders = Map.copyOf(requiredHeaders);
    }

    @Override
    public String toString() {
        return "UploadSlotView[imageId=" + imageId + "]";
    }
}
