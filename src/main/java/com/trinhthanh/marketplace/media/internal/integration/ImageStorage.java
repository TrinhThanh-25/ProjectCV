package com.trinhthanh.marketplace.media.internal.integration;

import java.time.Duration;
import java.util.OptionalLong;

/** Port: the object storage that holds raw uploads and the stored sizes. The S3 client behind it is an adapter detail. */
public interface ImageStorage {

    /**
     * Presigns a PUT of one object. The URL signs the exact {@code contentType} and {@code sizeBytes}, so storage
     * refuses any other type or length.
     */
    PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor);

    /** The size in bytes of the object, or empty if there is none. Reads the head only. */
    OptionalLong sizeOf(String key);

    /** The bytes of an object that {@link #sizeOf} found. */
    byte[] read(String key);

    /** Writes an object, replacing any at that key. */
    void write(String key, String contentType, byte[] bytes);

    /** Deletes an object. Deleting a missing one is not an error. */
    void delete(String key);
}
