package com.trinhthanh.marketplace.media.internal.integration;

import java.util.Map;

/**
 * A presigned PUT. The URL carries a signature that grants upload rights, so this record has no {@code toString} that
 * would print it (security.md#uploads: presigned URLs are never logged).
 *
 * @param url the URL to PUT to
 * @param requiredHeaders the headers the PUT must send, exactly: the signed {@code Content-Type} and
 *     {@code Content-Length}
 */
public record PresignedUpload(String url, Map<String, String> requiredHeaders) {

    public PresignedUpload {
        requiredHeaders = Map.copyOf(requiredHeaders);
    }

    @Override
    public String toString() {
        return "PresignedUpload[redacted]";
    }
}
