package com.trinhthanh.marketplace.media.internal.web.buyer.response;

import com.trinhthanh.marketplace.media.internal.service.UploadSlotView;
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

    /** The response for a slot the service issued. */
    public static UploadSlotResponse from(UploadSlotView slot) {
        return new UploadSlotResponse(slot.imageId(), slot.uploadUrl(), slot.requiredHeaders(), slot.expiresAt());
    }

    @Override
    public String toString() {
        return "UploadSlotResponse[imageId=" + imageId + "]";
    }
}
