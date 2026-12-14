package com.trinhthanh.marketplace.notification.internal.integration.exception;

/**
 * An email could not be handed to the mail server. It never holds the address or the body, and carries no cause, since
 * the mail server's own exception may name the address.
 */
public class MailDeliveryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MailDeliveryException(String message) {
        super(message);
    }
}
