package com.trinhthanh.marketplace.testsupport;

import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * The mail sender of integration tests, in place of the SMTP connection: it records every message instead of sending
 * it. It sits below the application's own sender, so the real templates and message building run. Emails go out
 * asynchronously after commit, so a test reads them with {@link #awaitTo}.
 */
public final class RecordingMailSender extends JavaMailSenderImpl {

    private static final Duration PATIENCE = Duration.ofSeconds(10);

    private final List<CapturedMail> sent = new CopyOnWriteArrayList<>();
    private volatile boolean failing;

    /**
     * While true, every send fails the way a mail server that rejects the recipient would: the exception names the
     * address, as a real SMTP error often does. A test must switch it off again.
     */
    public void failSends(boolean failing) {
        this.failing = failing;
    }

    @Override
    protected void doSend(MimeMessage[] mimeMessages, Object @Nullable [] originalMessages) {
        if (failing) {
            throw new MailSendException("The mail server rejected " + recipientsOf(mimeMessages));
        }
        for (MimeMessage message : mimeMessages) {
            sent.add(CapturedMail.of(message));
        }
    }

    /** Every mail sent to {@code email} so far, oldest first. */
    public List<CapturedMail> sentTo(String email) {
        return sent.stream().filter(mail -> mail.to().equalsIgnoreCase(email)).toList();
    }

    /** Waits until a mail to {@code email} that fits {@code matching} was sent, and returns the newest such one. */
    public CapturedMail awaitTo(String email, Predicate<CapturedMail> matching) {
        Awaitility.await().atMost(PATIENCE).until(() -> sentTo(email).stream().anyMatch(matching));
        return sentTo(email).stream()
                .filter(matching)
                .reduce((first, second) -> second)
                .orElseThrow();
    }

    /** Waits for the first mail to {@code email}. */
    public CapturedMail awaitTo(String email) {
        return awaitTo(email, mail -> true);
    }

    private static String recipientsOf(MimeMessage[] messages) {
        StringBuilder recipients = new StringBuilder();
        for (MimeMessage message : messages) {
            recipients.append(CapturedMail.of(message).to()).append(' ');
        }
        return recipients.toString().strip();
    }
}
