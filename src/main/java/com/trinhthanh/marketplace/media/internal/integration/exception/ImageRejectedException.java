package com.trinhthanh.marketplace.media.internal.integration.exception;

/** The bytes are not a picture of the declared type, or cannot be decoded. The message is safe to show the User. */
public class ImageRejectedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ImageRejectedException(String reason) {
        super(reason);
    }

    public ImageRejectedException(String reason, Throwable cause) {
        super(reason, cause);
    }
}
