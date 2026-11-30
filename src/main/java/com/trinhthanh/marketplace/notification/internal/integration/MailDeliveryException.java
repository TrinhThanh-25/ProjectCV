package com.trinhthanh.marketplace.notification.internal.integration;

/** An email could not be handed to the mail server. The message never holds the address or the body. */
public class MailDeliveryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
