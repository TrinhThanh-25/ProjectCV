package com.trinhthanh.marketplace.notification.internal.integration;

/** One email to send: the address it goes to, its subject, and its plain-text and HTML bodies. */
public record OutgoingMail(String to, String subject, String text, String html) {

    /** Keeps the address and the bodies, which may hold a code, out of logs. */
    @Override
    public String toString() {
        return "OutgoingMail[subject=" + subject + "]";
    }
}
