package com.trinhthanh.marketplace.identity.internal.service.google;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.integration.GoogleIdToken;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What we require of a Google ID token once its signature is known to be Google's (security.md#login-and-account): the
 * issuer, an audience of ours, an expiry that has not passed, and an email Google has verified. A rejection is logged at
 * INFO with its reason only, never the token or the Google {@code sub}.
 */
final class GoogleIdTokenRules {

    static final int DISPLAY_NAME_MAX = 100;

    private static final Logger LOG = LoggerFactory.getLogger(GoogleIdTokenRules.class);
    private static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");
    /** The same tolerance as Spring Security's default timestamp check. */
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    private static final int EMAIL_MAX = 254;

    private GoogleIdTokenRules() {}

    /** Who a checked ID token says is signing in. The email is normalised and the display name is ready to store. */
    record GoogleIdentity(String subject, String email, String displayName) {}

    /** The order is the one in the spec: issuer, audience, expiry, then the email. */
    static GoogleIdentity identityOf(GoogleIdToken token, Set<String> clientIds, Instant now) {
        String issuer = token.issuer();
        if (issuer == null || !ISSUERS.contains(issuer)) {
            throw invalid("issuer");
        }
        if (token.audience().stream().noneMatch(clientIds::contains)) {
            throw invalid("audience");
        }
        Instant expiresAt = token.expiresAt();
        if (expiresAt == null || !expiresAt.plus(CLOCK_SKEW).isAfter(now)) {
            throw invalid("expiry");
        }
        String subject = token.subject();
        if (subject == null || subject.isBlank()) {
            throw invalid("subject");
        }
        if (!token.emailVerified()) {
            LOG.info("Google ID token rejected: unverified email");
            throw new DomainException(IdentityErrorCode.IDENTITY_GOOGLE_EMAIL_NOT_VERIFIED);
        }
        String rawEmail = token.email();
        if (rawEmail == null || rawEmail.isBlank() || rawEmail.strip().length() > EMAIL_MAX) {
            throw invalid("email");
        }
        String email = rawEmail.strip().toLowerCase(Locale.ROOT);
        return new GoogleIdentity(subject, email, displayName(token.name(), email));
    }

    /** The Google {@code name}, trimmed and cut to 100 characters, or the local part of the email when it has none. */
    static String displayName(@Nullable String googleName, String email) {
        String name = googleName == null ? "" : googleName.strip();
        if (name.isEmpty()) {
            int at = email.indexOf('@');
            name = at > 0 ? email.substring(0, at) : email;
        }
        if (name.codePointCount(0, name.length()) > DISPLAY_NAME_MAX) {
            name = name.substring(0, name.offsetByCodePoints(0, DISPLAY_NAME_MAX));
        }
        return name;
    }

    static DomainException invalid(String reason) {
        LOG.info("Google ID token rejected: {}", reason);
        return new DomainException(IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }
}
