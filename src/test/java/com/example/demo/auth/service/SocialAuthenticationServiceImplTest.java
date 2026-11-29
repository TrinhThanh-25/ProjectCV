package com.example.demo.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import com.example.demo.auth.oauth2.service.impl.SocialAuthenticationServiceImpl;

class SocialAuthenticationServiceImplTest {

    private final SocialAuthenticationServiceImpl service = new SocialAuthenticationServiceImpl();

    @Test
    void validateProvider_shouldAcceptGoogleRegistration() {
        assertDoesNotThrow(() -> service.validateProvider("google", "google"));
    }

    @ParameterizedTest(name = "registration={0} → unsupported")
    @NullAndEmptySource
    @ValueSource(strings = { "facebook", "GOOGLE" })
    void validateProvider_shouldRejectUnsupportedRegistration(String registration) {
        OAuth2AuthenticationException exception = assertThrows(
            OAuth2AuthenticationException.class,
            () -> service.validateProvider(registration, "google")
        );

        assertThat(exception.getError().getErrorCode()).isEqualTo("unsupported_social_provider");
    }

    @Test
    void socialLoginFailed_shouldPreserveCauseAndUsePublicErrorCode() {
        RuntimeException cause = new IllegalStateException("Database detail");
        OAuth2AuthenticationException exception = service.socialLoginFailed(cause);

        assertThat(exception).hasCause(cause);
        assertThat(exception.getError().getErrorCode()).isEqualTo("social_login_failed");
    }
}
