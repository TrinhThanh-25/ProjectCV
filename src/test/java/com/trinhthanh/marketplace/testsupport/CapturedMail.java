package com.trinhthanh.marketplace.testsupport;

import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** One email the application handed to the mail sender: who it is for, its subject, and its two bodies. */
public record CapturedMail(
        String to,
        String from,
        String subject,
        @Nullable String text,
        @Nullable String html) {

    private static final Pattern CODE = Pattern.compile("(?<!\\d)\\d{6}(?!\\d)");
    private static final Pattern RESET_LINK = Pattern.compile("https?://\\S+/reset-password\\?token=([A-Za-z0-9_-]+)");

    /** Reads a MIME message the way a mail client would: the plain-text and HTML parts are found at any depth. */
    static CapturedMail of(MimeMessage message) {
        try {
            // A message that was never sent has no content-type headers yet: this writes them, as sending would.
            message.saveChanges();
            String[] bodies = new String[2];
            collect(message, bodies);
            return new CapturedMail(
                    ((InternetAddress) message.getAllRecipients()[0]).getAddress(),
                    ((InternetAddress) message.getFrom()[0]).getAddress(),
                    message.getSubject(),
                    bodies[0],
                    bodies[1]);
        } catch (Exception e) {
            throw new IllegalStateException("The captured message cannot be read", e);
        }
    }

    private static void collect(Part part, String[] bodies) throws Exception {
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart child = multipart.getBodyPart(i);
                collect(child, bodies);
            }
        } else if (part.isMimeType("text/plain")) {
            bodies[0] = (String) part.getContent();
        } else if (part.isMimeType("text/html")) {
            bodies[1] = (String) part.getContent();
        }
    }

    /** The 6-digit Verification code in the plain-text part. */
    public String verificationCode() {
        return firstCodeIn(text);
    }

    private static String firstCodeIn(@Nullable String body) {
        if (body == null) {
            throw new IllegalStateException("The mail has no such part");
        }
        Matcher matcher = CODE.matcher(body);
        if (!matcher.find()) {
            throw new IllegalStateException("No 6-digit code in the mail");
        }
        return matcher.group();
    }

    /** The 6-digit code in the HTML part. */
    public String verificationCodeInHtml() {
        return firstCodeIn(html);
    }

    /** The Reset link in the plain-text part. */
    public String resetLink() {
        return resetLinkMatcher(text).group();
    }

    /** The token in the Reset link of the plain-text part, as the frontend would read it from the address bar. */
    public String resetToken() {
        return resetLinkMatcher(text).group(1);
    }

    /** The token in the Reset link of the HTML part. */
    public String resetTokenInHtml() {
        return resetLinkMatcher(html).group(1);
    }

    private static Matcher resetLinkMatcher(@Nullable String body) {
        if (body == null) {
            throw new IllegalStateException("The mail has no such part");
        }
        Matcher matcher = RESET_LINK.matcher(body);
        if (!matcher.find()) {
            throw new IllegalStateException("No Reset link in the mail");
        }
        return matcher;
    }
}
