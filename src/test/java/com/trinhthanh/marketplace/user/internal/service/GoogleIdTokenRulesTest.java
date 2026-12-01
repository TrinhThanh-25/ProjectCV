package com.trinhthanh.marketplace.user.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.integration.GoogleIdToken;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GoogleIdTokenRulesTest {

    private static final Instant NOW = TestInfrastructure.NOW;
    private static final Set<String> CLIENTS = Set.of("web", "android");

    private static GoogleIdToken token(
            @Nullable String issuer,
            List<String> audience,
            @Nullable Instant expiresAt,
            boolean emailVerified,
            @Nullable String email,
            @Nullable String name) {
        return new GoogleIdToken(issuer, audience, expiresAt, "sub-1", email, emailVerified, name);
    }

    private static GoogleIdToken valid() {
        return token("https://accounts.google.com", List.of("web"), NOW.plusSeconds(600), true, "a@x.com", "Alice");
    }

    private static void assertCode(GoogleIdToken token, Set<String> clients, UserErrorCode code) {
        assertThatThrownBy(() -> GoogleIdTokenRules.identityOf(token, clients, NOW))
                .isInstanceOfSatisfying(
                        DomainException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    @Test
    @DisplayName("A valid token passes, with either spelling of the issuer")
    void validTokenPasses() {
        assertThatCode(() -> GoogleIdTokenRules.identityOf(valid(), CLIENTS, NOW))
                .doesNotThrowAnyException();
        GoogleIdToken bare =
                token("accounts.google.com", List.of("android"), NOW.plusSeconds(1), true, "a@x.com", null);
        assertThatCode(() -> GoogleIdTokenRules.identityOf(bare, CLIENTS, NOW)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("An empty allowlist refuses every token")
    void emptyAllowlistRefusesEverything() {
        assertCode(valid(), Set.of(), UserErrorCode.USER_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("A token with several audiences passes when one of them is ours")
    void oneOfSeveralAudiences() {
        GoogleIdToken token = token(
                "https://accounts.google.com",
                List.of("other", "android"),
                NOW.plusSeconds(600),
                true,
                "a@x.com",
                null);
        assertThatCode(() -> GoogleIdTokenRules.identityOf(token, CLIENTS, NOW)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("A missing or foreign issuer, an unknown audience and a missing expiry are all invalid")
    void invalidTokens() {
        assertCode(
                token(null, List.of("web"), NOW.plusSeconds(600), true, "a@x.com", null),
                CLIENTS,
                UserErrorCode.USER_GOOGLE_TOKEN_INVALID);
        assertCode(
                token("https://evil.example", List.of("web"), NOW.plusSeconds(600), true, "a@x.com", null),
                CLIENTS,
                UserErrorCode.USER_GOOGLE_TOKEN_INVALID);
        assertCode(
                token("accounts.google.com", List.of(), NOW.plusSeconds(600), true, "a@x.com", null),
                CLIENTS,
                UserErrorCode.USER_GOOGLE_TOKEN_INVALID);
        assertCode(
                token("accounts.google.com", List.of("web"), null, true, "a@x.com", null),
                CLIENTS,
                UserErrorCode.USER_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("Expiry allows 60 seconds of clock skew and no more")
    void expiryAllowsSkew() {
        GoogleIdToken withinSkew =
                token("accounts.google.com", List.of("web"), NOW.minus(Duration.ofSeconds(59)), true, "a@x.com", null);
        GoogleIdToken beyondSkew =
                token("accounts.google.com", List.of("web"), NOW.minus(Duration.ofSeconds(60)), true, "a@x.com", null);

        assertThatCode(() -> GoogleIdTokenRules.identityOf(withinSkew, CLIENTS, NOW))
                .doesNotThrowAnyException();
        assertCode(beyondSkew, CLIENTS, UserErrorCode.USER_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("An unverified email is 403, even when the token is also otherwise fine")
    void unverifiedEmail() {
        assertCode(
                token("accounts.google.com", List.of("web"), NOW.plusSeconds(60), false, "a@x.com", null),
                CLIENTS,
                UserErrorCode.USER_GOOGLE_EMAIL_NOT_VERIFIED);
    }

    @Test
    @DisplayName("A verified token with no email, a blank one or one over 254 characters is invalid")
    void unusableEmail() {
        for (String email : new String[] {null, "  ", "a".repeat(250) + "@x.com"}) {
            assertCode(
                    token("accounts.google.com", List.of("web"), NOW.plusSeconds(60), true, email, null),
                    CLIENTS,
                    UserErrorCode.USER_GOOGLE_TOKEN_INVALID);
        }
    }

    @Test
    @DisplayName("The identity has the email trimmed and in lower case, and the name ready to store")
    void identityIsNormalised() {
        GoogleIdToken token = token(
                "accounts.google.com", List.of("web"), NOW.plusSeconds(60), true, "  Alice@Example.COM ", " Alice ");

        GoogleIdTokenRules.GoogleIdentity who = GoogleIdTokenRules.identityOf(token, CLIENTS, NOW);

        assertThat(who.subject()).isEqualTo("sub-1");
        assertThat(who.email()).isEqualTo("alice@example.com");
        assertThat(who.displayName()).isEqualTo("Alice");
    }

    @Test
    @DisplayName("The display name is the trimmed name, cut to 100 characters, else the local part of the email")
    void displayName() {
        assertThat(GoogleIdTokenRules.displayName(" Alice ", "a@x.com")).isEqualTo("Alice");
        assertThat(GoogleIdTokenRules.displayName("x".repeat(150), "a@x.com")).hasSize(100);
        assertThat(GoogleIdTokenRules.displayName(null, "bob@x.com")).isEqualTo("bob");
        assertThat(GoogleIdTokenRules.displayName("  ", "bob@x.com")).isEqualTo("bob");
    }

    @Test
    @DisplayName("Cutting the name never splits a character made of two UTF-16 units")
    void displayNameKeepsSurrogatePairsWhole() {
        String emoji = "😀";
        String name = emoji.repeat(101);

        String result = GoogleIdTokenRules.displayName(name, "a@x.com");

        assertThat(result.codePointCount(0, result.length())).isEqualTo(100);
        assertThat(result).isEqualTo(emoji.repeat(100));
    }
}
