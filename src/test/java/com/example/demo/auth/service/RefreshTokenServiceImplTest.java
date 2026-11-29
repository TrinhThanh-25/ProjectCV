package com.example.demo.auth.service;

import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.auth.config.RefreshTokenProperties;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.entity.RefreshSession;
import com.example.demo.auth.entity.RefreshToken;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import com.example.demo.auth.repository.RefreshSessionRepository;
import com.example.demo.auth.repository.RefreshTokenRepository;
import com.example.demo.auth.service.impl.RefreshTokenServiceImpl;
import com.example.demo.auth.validator.RefreshTokenValidator;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.service.UserService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceImplTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final String RAW_TOKEN = "A".repeat(43);

    @Mock RefreshSessionRepository refreshSessionRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock UserService userService;
    @Mock JwtTokenService jwtTokenService;

    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenServiceImpl(refreshSessionRepository, refreshTokenRepository,
            userService, jwtTokenService, new AccountStatusUserDetailsChecker(), new RefreshTokenValidator(),
            new RefreshTokenProperties(Duration.ofDays(7), Duration.ofDays(30), Duration.ofDays(1)),
            Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createTokens_shouldPersistOnlyHashAndIssueSevenDayTokenWithinThirtyDaySession() throws Exception {
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of());
        when(userService.getUserEntity("alice")).thenReturn(activeUser());
        when(jwtTokenService.generateAccessToken(authentication)).thenReturn("signed-access");
        when(refreshSessionRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        TokenResponse result = service.createTokens(authentication);

        ArgumentCaptor<RefreshSession> session = ArgumentCaptor.forClass(RefreshSession.class);
        ArgumentCaptor<RefreshToken> token = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshSessionRepository).save(session.capture());
        verify(refreshTokenRepository).save(token.capture());
        assertThat(result.getAccessToken()).isEqualTo("signed-access");
        assertThat(Base64.getUrlDecoder().decode(result.getRefreshToken())).hasSize(32);
        assertThat(result.getRefreshTokenExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(session.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(30)));
        assertThat(token.getValue().getSession()).isSameAs(session.getValue());
        assertThat(token.getValue().getTokenHash()).isEqualTo(hash(result.getRefreshToken()))
            .isNotEqualTo(result.getRefreshToken());
    }

    @Test
    void refreshTokens_shouldConsumeOldTokenAndCapSuccessorAtSessionExpiry() throws Exception {
        RefreshToken token = stubLockedToken();
        token.getSession().setExpiresAt(NOW.plus(Duration.ofDays(2)));
        when(userService.getUserEntity(1L)).thenReturn(activeUser());
        when(jwtTokenService.generateAccessToken(any())).thenReturn("new-access");

        TokenResponse result = service.refreshTokens(RAW_TOKEN);

        assertThat(token.getUsedAt()).isEqualTo(NOW);
        assertThat(result.getAccessToken()).isEqualTo("new-access");
        assertThat(result.getRefreshToken()).isNotEqualTo(RAW_TOKEN);
        assertThat(result.getRefreshTokenExpiresAt()).isEqualTo(token.getSession().getExpiresAt());
        ArgumentCaptor<RefreshToken> successor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(successor.capture());
        assertThat(successor.getValue().getUsedAt()).isNull();
        assertThat(successor.getValue().getSession()).isSameAs(token.getSession());
    }

    @Test
    void refreshTokens_shouldRevokeSession_whenConsumedTokenIsReusedEvenAfterTokenExpiry() throws Exception {
        RefreshToken token = stubLockedToken();
        token.setUsedAt(NOW.minusSeconds(10));
        token.setExpiresAt(NOW.minusSeconds(1));

        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(RAW_TOKEN));

        assertThat(token.getSession().getRevokedAt()).isEqualTo(NOW);
        verifyNoInteractions(userService, jwtTokenService);
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void refreshTokens_shouldRejectExpiredUnusedTokenWithoutConsumingIt() throws Exception {
        RefreshToken token = stubLockedToken();
        token.setExpiresAt(NOW);

        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(RAW_TOKEN));

        assertThat(token.getUsedAt()).isNull();
        assertThat(token.getSession().getRevokedAt()).isNull();
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void refreshTokens_shouldRevokeSession_whenCurrentAccountIsDisabled() throws Exception {
        RefreshToken token = stubLockedToken();
        User user = activeUser();
        user.setAccountStatus(AccountStatus.INACTIVE);
        when(userService.getUserEntity(1L)).thenReturn(user);

        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(RAW_TOKEN));

        assertThat(token.getSession().getRevokedAt()).isEqualTo(NOW);
        assertThat(token.getUsedAt()).isNull();
        verifyNoInteractions(jwtTokenService);
    }

    @Test
    void refreshTokens_shouldLeaveTokenUnused_whenJwtIssuanceFails() throws Exception {
        RefreshToken token = stubLockedToken();
        when(userService.getUserEntity(1L)).thenReturn(activeUser());
        when(jwtTokenService.generateAccessToken(any())).thenThrow(new IllegalStateException("Signing failure"));

        assertThrows(IllegalStateException.class, () -> service.refreshTokens(RAW_TOKEN));

        assertThat(token.getUsedAt()).isNull();
        verify(refreshTokenRepository, never()).save(any());
    }

    @ParameterizedTest(name = "invalid refresh credential={0}")
    @NullAndEmptySource
    @ValueSource(strings = { " ", "short", "invalid/token" })
    void refreshTokens_shouldRejectMalformedTokenWithoutDatabaseAccess(String rawToken) {
        assertThrows(InvalidRefreshTokenException.class, () -> service.refreshTokens(rawToken));

        verifyNoInteractions(refreshSessionRepository, refreshTokenRepository, userService, jwtTokenService);
    }

    @Test
    void revokeSession_shouldIgnoreUnknownCredential() {
        service.revokeSession(RAW_TOKEN);

        verifyNoInteractions(refreshSessionRepository, userService, jwtTokenService);
    }

    @Test
    void deleteExpiredSessions_shouldApplyRetentionToAbsoluteSessionExpiry() {
        when(refreshSessionRepository.deleteExpiredSessions(NOW.minus(Duration.ofDays(1)))).thenReturn(3);

        assertThat(service.deleteExpiredSessions()).isEqualTo(3);
    }

    private RefreshToken stubLockedToken() throws Exception {
        RefreshSession session = RefreshSession.builder().id(UUID.randomUUID()).user(activeUser())
            .createdAt(NOW.minusSeconds(60)).expiresAt(NOW.plus(Duration.ofDays(30))).build();
        RefreshToken token = RefreshToken.builder().id(UUID.randomUUID()).session(session).tokenHash(hash(RAW_TOKEN))
            .createdAt(NOW.minusSeconds(60)).expiresAt(NOW.plus(Duration.ofDays(7))).build();
        when(refreshTokenRepository.findSessionIdByTokenHash(token.getTokenHash())).thenReturn(Optional.of(session.getId()));
        when(refreshSessionRepository.findForUpdateById(session.getId())).thenReturn(Optional.of(session));
        when(refreshTokenRepository.findByTokenHashAndSessionId(token.getTokenHash(), session.getId()))
            .thenReturn(Optional.of(token));
        return token;
    }

    private String hash(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    }
}
