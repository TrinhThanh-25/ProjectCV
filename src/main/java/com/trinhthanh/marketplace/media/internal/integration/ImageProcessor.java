package com.trinhthanh.marketplace.media.internal.integration;

import com.trinhthanh.marketplace.media.internal.integration.exception.ImageRejectedException;

/** Port: turns an uploaded picture into the stored WebP sizes. The library behind it is an adapter detail. */
public interface ImageProcessor {

    /**
     * Reads the size from the file header without decoding the pixels, after checking that the magic bytes match
     * {@code declaredContentType}.
     *
     * @throws ImageRejectedException if the bytes are not a picture of that type
     */
    ImageDimensions readDimensions(byte[] original, String declaredContentType);

    /**
     * Decodes the picture, applies its EXIF orientation, converts it to sRGB (alpha is kept, only the first frame of
     * an animation is used) and writes every {@link ImageSize} as WebP with no metadata.
     *
     * @throws ImageRejectedException if the bytes are not a picture of that type, or cannot be decoded
     */
    ProcessedImage process(byte[] original, String declaredContentType);
}
