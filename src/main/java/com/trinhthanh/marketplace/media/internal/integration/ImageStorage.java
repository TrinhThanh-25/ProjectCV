package com.trinhthanh.marketplace.media.internal.integration;

import java.time.Duration;

/** Port: the object storage that holds raw uploads and the stored sizes. The S3 client behind it is an adapter detail. */
public interface ImageStorage {

    /**
     * Presigns a PUT of one object. The URL signs the exact {@code contentType} and {@code sizeBytes}, so storage
     * refuses any other type or length.
     */
    PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor);
}
