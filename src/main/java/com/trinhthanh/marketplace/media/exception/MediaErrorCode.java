package com.trinhthanh.marketplace.media.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The {@code media} module's error codes (api.md#error-code-catalog). Never renamed or reused for another meaning. */
public enum MediaErrorCode implements ErrorCode {
    MEDIA_IMAGE_NOT_FOUND(404, "The image does not exist."),
    MEDIA_IMAGE_NOT_UPLOADED(409, "The file has not been uploaded yet. Upload it, then confirm again."),
    MEDIA_IMAGE_REJECTED(422, "The file is not an acceptable picture."),
    MEDIA_TOO_MANY_PENDING(
            409, "Too many uploads are waiting to be confirmed. Confirm them or wait for them to be discarded."),
    MEDIA_PROCESSING_BUSY(503, "Too many pictures are being processed. Try again shortly."),
    MEDIA_IMAGE_NOT_USABLE(422, "One or more images cannot be used.");

    private final int httpStatus;
    private final String description;

    MediaErrorCode(int httpStatus, String description) {
        this.httpStatus = httpStatus;
        this.description = description;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }

    @Override
    public String description() {
        return description;
    }
}
