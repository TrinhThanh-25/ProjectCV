package com.example.demo.auth.service.impl;

import com.example.demo.auth.config.RefreshTokenProperties;
import com.example.demo.auth.converter.RefreshSessionConverter;
import com.example.demo.auth.dto.response.SessionResponse;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.entity.RefreshSession;
import com.example.demo.auth.entity.RefreshToken;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import com.example.demo.auth.repository.RefreshSessionRepository;
import com.example.demo.auth.repository.RefreshTokenRepository;
import com.example.demo.auth.security.CustomUserDetails;
import com.example.demo.auth.service.JwtTokenService;
import com.example.demo.auth.service.RefreshTokenService;
import com.example.demo.auth.validator.RefreshTokenValidator;
import com.example.demo.common.exception.DataConsistencyException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RefreshTokenServiceImpl implements RefreshTokenService {
    private final RefreshSessionRepository refreshSessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserService userService;
    private final JwtTokenService jwtTokenService;
    private final AccountStatusUserDetailsChecker accountStatusChecker;
    private final RefreshTokenValidator validator;
    private final RefreshTokenProperties properties;
    private final Clock authClock;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SessionResponse> getSessions(Long userId, String rawToken, Pageable pageable) {
        validator.validateTokenFormat(rawToken);
        String hash = hashToken(rawToken);
        UUID currentId = refreshTokenRepository.findSessionIdByTokenHash(hash)
            .orElseThrow(InvalidRefreshTokenException::new);
        RefreshToken token = refreshTokenRepository.findByTokenHashAndSessionId(hash, currentId)
            .orElseThrow(InvalidRefreshTokenException::new);
        RefreshSession current = token.getSession();
        if (!current.getUser().getId().equals(userId) || token.getUsedAt() != null) {
            throw new InvalidRefreshTokenException();
        }
        Instant now = authClock.instant();
        validator.validateSession(current, now);
        validator.validateToken(token, now);
        return RefreshSessionConverter.toResponse(
            refreshSessionRepository.findByUserIdAndRevokedAtIsNullAndExpiresAtAfter(userId, now, pageable),
            currentId);
    }

    @Override
    @Transactional
    public TokenResponse createTokens(Authentication authentication) {
        User user = userService.getUserEntity(authentication.getName());
        accountStatusChecker.check(new CustomUserDetails(user));
        Instant now = authClock.instant();
        RefreshSession session = refreshSessionRepository.save(RefreshSession.builder()
            .user(user).createdAt(now).expiresAt(now.plus(properties.sessionTtl())).build());
        String accessToken = jwtTokenService.generateAccessToken(authentication);
        return issueToken(session, accessToken, now);
    }

    @Override
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public TokenResponse refreshTokens(String rawToken) {
        validator.validateTokenFormat(rawToken);
        String hash = hashToken(rawToken);
        RefreshSession session = getLockedSession(hash);
        Instant now = authClock.instant();
        validator.validateSession(session, now);
        RefreshToken token = refreshTokenRepository.findByTokenHashAndSessionId(hash, session.getId())
            .orElseThrow(InvalidRefreshTokenException::new);
        if (token.getUsedAt() != null) {
            session.setRevokedAt(now);
            throw new InvalidRefreshTokenException();
        }
        validator.validateToken(token, now);
        Authentication authentication = getCurrentAuthentication(session, now);
        String accessToken = jwtTokenService.generateAccessToken(authentication);
        token.setUsedAt(now);
        return issueToken(session, accessToken, now);
    }

    @Override
    @Transactional
    public void revokeSession(String rawToken) {
        if (!validator.isTokenFormatValid(rawToken)) {
            return;
        }
        Optional<UUID> sessionId = refreshTokenRepository.findSessionIdByTokenHash(hashToken(rawToken));
        if (sessionId.isEmpty()) {
            return;
        }
        refreshSessionRepository.findForUpdateById(sessionId.get()).ifPresent(session -> {
            if (session.getRevokedAt() == null) {
                session.setRevokedAt(authClock.instant());
            }
        });
    }

    @Override
    @Transactional
    public void revokeOtherSessions(Long userId, String rawToken) {
        validator.validateTokenFormat(rawToken);
        String hash = hashToken(rawToken);
        UUID currentId = refreshTokenRepository.findSessionIdByTokenHash(hash)
            .orElseThrow(InvalidRefreshTokenException::new);
        List<RefreshSession> sessions = refreshSessionRepository.findAllForUpdateByUserId(userId);
        RefreshSession current = sessions.stream().filter(session -> session.getId().equals(currentId))
            .findFirst().orElseThrow(InvalidRefreshTokenException::new);
        Instant now = authClock.instant();
        validator.validateSession(current, now);
        RefreshToken token = refreshTokenRepository.findByTokenHashAndSessionId(hash, currentId)
            .orElseThrow(InvalidRefreshTokenException::new);
        validator.validateToken(token, now);
        if (token.getUsedAt() != null) {
            throw new InvalidRefreshTokenException();
        }
        sessions.stream()
            .filter(session -> !session.getId().equals(currentId))
            .filter(session -> session.getRevokedAt() == null && now.isBefore(session.getExpiresAt()))
            .forEach(session -> session.setRevokedAt(now));
    }

    @Override
    @Transactional
    public void revokeSession(Long userId, UUID sessionId) {
        RefreshSession session = refreshSessionRepository.findForUpdateByIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        if (session.getRevokedAt() == null) {
            session.setRevokedAt(authClock.instant());
        }
    }

    @Override
    @Transactional
    public int deleteExpiredSessions() {
        return refreshSessionRepository.deleteExpiredSessions(
            authClock.instant().minus(properties.cleanupRetention())
        );
    }

    private RefreshSession getLockedSession(String hash) {
        UUID sessionId = refreshTokenRepository.findSessionIdByTokenHash(hash)
            .orElseThrow(InvalidRefreshTokenException::new);
        return refreshSessionRepository.findForUpdateById(sessionId)
            .orElseThrow(InvalidRefreshTokenException::new);
    }

    private Authentication getCurrentAuthentication(RefreshSession session, Instant now) {
        try {
            User user = userService.getUserEntity(session.getUser().getId());
            CustomUserDetails details = new CustomUserDetails(user);
            accountStatusChecker.check(details);
            return UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities());
        } catch (ResourceNotFoundException | AccountStatusException exception) {
            session.setRevokedAt(now);
            throw new InvalidRefreshTokenException();
        }
    }

    private TokenResponse issueToken(RefreshSession session, String accessToken, Instant now) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant tokenExpiry = now.plus(properties.tokenTtl());
        Instant expiresAt = tokenExpiry.isBefore(session.getExpiresAt()) ? tokenExpiry : session.getExpiresAt();
        refreshTokenRepository.save(RefreshToken.builder().session(session).tokenHash(hashToken(rawToken))
            .createdAt(now).expiresAt(expiresAt).build());
        return TokenResponse.builder().accessToken(accessToken).refreshToken(rawToken)
            .refreshTokenExpiresAt(expiresAt).build();
    }

    private String hashToken(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new DataConsistencyException("SHA-256 is unavailable", exception);
        }
    }
}
