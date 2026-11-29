package com.trinhthanh.marketplace.platform.internal.error;

import java.io.IOException;

/**
 * The request body went past the configured limit while it was being read. An {@link IOException}, so message
 * converters pass it up in their cause chain, where the advice recognises it and answers 413 {@code PAYLOAD_TOO_LARGE}.
 */
public final class RequestBodyTooLargeException extends IOException {

    public RequestBodyTooLargeException(long limitBytes) {
        super("The request body is larger than " + limitBytes + " bytes");
    }
}
