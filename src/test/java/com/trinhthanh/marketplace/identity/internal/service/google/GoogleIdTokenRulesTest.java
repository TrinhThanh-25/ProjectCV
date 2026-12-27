package com.trinhthanh.marketplace.identity.internal.service.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.integration.GoogleIdToken;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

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

    private static void assertCode(GoogleIdToken token, Set<String> clients, IdentityErrorCode code) {
        assertThatThrownBy(() -> GoogleIdTokenRules.identityOf(token, clients, NOW))
                .isInstanceOfSatisfying(
                        DomainException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    @Test
    @DisplayName("A valid token passes")
    void validTokenPasses() {
        // given
        GoogleIdToken token = valid();

        // when / then
        assertThatCode(() -> GoogleIdTokenRules.identityOf(token, CLIENTS, NOW)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("The issuer may be spelled accounts.google.com, without the scheme")
    void bareIssuerPasses() {
        // given
        GoogleIdToken bare =
                token("accounts.google.com", List.of("android"), NOW.plusSeconds(1), true, "a@x.com", null);

        // when / then
        assertThatCode(() -> GoogleIdTokenRules.identityOf(bare, CLIENTS, NOW)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("An empty allowlist refuses every token")
    void emptyAllowlistRefusesEverything() {
        // given
        GoogleIdToken token = valid();

        // when / then
        assertCode(token, Set.of(), IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("A token with several audiences passes when one of them is ours")
    void oneOfSeveralAudiences() {
        // given
        GoogleIdToken token = token(
                "https://accounts.google.com",
                List.of("other", "android"),
                NOW.plusSeconds(600),
                true,
                "a@x.com",
                null);

        // when / then
        assertThatCode(() -> GoogleIdTokenRules.identityOf(token, CLIENTS, NOW)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("A token with no issuer is invalid")
    void missingIssuer() {
        // given
        GoogleIdToken token = token(null, List.of("web"), NOW.plusSeconds(600), true, "a@x.com", null);

        // when / then
        assertCode(token, CLIENTS, IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("A token from a foreign issuer is invalid")
    void foreignIssuer() {
        // given
        GoogleIdToken token =
                token("https://evil.example", List.of("web"), NOW.plusSeconds(600), true, "a@x.com", null);

        // when / then
        assertCode(token, CLIENTS, IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("A token for an unknown audience is invalid")
    void unknownAudience() {
        // given
        GoogleIdToken token = token("accounts.google.com", List.of(), NOW.plusSeconds(600), true, "a@x.com", null);

        // when / then
        assertCode(token, CLIENTS, IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("A token with no expiry is invalid")
    void missingExpiry() {
        // given
        GoogleIdToken token = token("accounts.google.com", List.of("web"), null, true, "a@x.com", null);

        // when / then
        assertCode(token, CLIENTS, IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("A token that expired 59 seconds ago still passes, inside the 60 seconds of clock skew")
    void expiryWithinSkewPasses() {
        // given
        GoogleIdToken withinSkew =
                token("accounts.google.com", List.of("web"), NOW.minus(Duration.ofSeconds(59)), true, "a@x.com", null);

        // when / then
        assertThatCode(() -> GoogleIdTokenRules.identityOf(withinSkew, CLIENTS, NOW))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("A token that expired 60 seconds ago is invalid, beyond the clock skew")
    void expiryBeyondSkewIsInvalid() {
        // given
        GoogleIdToken beyondSkew =
                token("accounts.google.com", List.of("web"), NOW.minus(Duration.ofSeconds(60)), true, "a@x.com", null);

        // when / then
        assertCode(beyondSkew, CLIENTS, IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("An unverified email is 403, even when the token is also otherwise fine")
    void unverifiedEmail() {
        // given
        GoogleIdToken token = token("accounts.google.com", List.of("web"), NOW.plusSeconds(60), false, "a@x.com", null);

        // when / then
        assertCode(token, CLIENTS, IdentityErrorCode.IDENTITY_GOOGLE_EMAIL_NOT_VERIFIED);
    }

    static Stream<@Nullable String> unusableEmails() {
        return Stream.of(null, "  ", "a".repeat(250) + "@x.com");
    }

    @ParameterizedTest
    @MethodSource("unusableEmails")
    @DisplayName("A verified token with no email, a blank one or one over 254 characters is invalid")
    void unusableEmail(@Nullable String email) {
        // given
        GoogleIdToken token = token("accounts.google.com", List.of("web"), NOW.plusSeconds(60), true, email, null);

        // when / then
        assertCode(token, CLIENTS, IdentityErrorCode.IDENTITY_GOOGLE_TOKEN_INVALID);
    }

    @Test
    @DisplayName("The identity has the email trimmed and in lower case, and the name ready to store")
    void identityIsNormalised() {
        // given
        GoogleIdToken token = token(
                "accounts.google.com", List.of("web"), NOW.plusSeconds(60), true, "  Alice@Example.COM ", " Alice ");

        // when
        GoogleIdTokenRules.GoogleIdentity who = GoogleIdTokenRules.identityOf(token, CLIENTS, NOW);

        // then
        assertThat(who.subject()).isEqualTo("sub-1");
        assertThat(who.email()).isEqualTo("alice@example.com");
        assertThat(who.displayName()).isEqualTo("Alice");
    }

    @Test
    @DisplayName("The display name is the trimmed name")
    void displayNameIsTrimmed() {
        // when / then
        assertThat(GoogleIdTokenRules.displayName(" Alice ", "a@x.com")).isEqualTo("Alice");
    }

    @Test
    @DisplayName("The display name is cut to 100 characters")
    void displayNameIsCut() {
        // when / then
        assertThat(GoogleIdTokenRules.displayName("x".repeat(150), "a@x.com")).hasSize(100);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    @DisplayName("Without a name, the display name is the local part of the email")
    void displayNameFallsBackToTheEmail(@Nullable String name) {
        // when / then
        assertThat(GoogleIdTokenRules.displayName(name, "bob@x.com")).isEqualTo("bob");
    }

    @Test
    @DisplayName("Cutting the name never splits a character made of two UTF-16 units")
    void displayNameKeepsSurrogatePairsWhole() {
        // given
        String emoji = "😀";
        String name = emoji.repeat(101);

        // when
        String result = GoogleIdTokenRules.displayName(name, "a@x.com");

        // then
        assertThat(result.codePointCount(0, result.length())).isEqualTo(100);
        assertThat(result).isEqualTo(emoji.repeat(100));
    }
}
