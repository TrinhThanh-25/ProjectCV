package com.trinhthanh.marketplace.user.internal.service.auth;

import com.trinhthanh.marketplace.user.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.user.internal.service.session.SessionService;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Register, login, refresh and logout. This class is not transactional on purpose: the slow password hash runs outside
 * any transaction, and a failure (which throws) must not roll back what has to survive it, such as a lockout count or
 * the revocation after a reused refresh token. The transactions are in {@link AccountService} and
 * {@link SessionService}.
 */
@Service
public class AuthService {

    private final PasswordEncoder passwordEncoder;
    private final AccountService accounts;

    public AuthService(PasswordEncoder passwordEncoder, AccountService accounts) {
        this.passwordEncoder = passwordEncoder;
        this.accounts = accounts;
    }

    /**
     * {@code email} must already be normalised (trimmed and in lower case). The Verification code sent at register
     * counts toward the per-IP send limit, checked before the account exists.
     */
    public IssuedTokens register(
            String email, String password, String displayName, @Nullable String userAgent, String clientIp) {
        String hash = passwordEncoder.encode(password);
        try {
            return accounts.register(email, hash, displayName, userAgent);
        } catch (DataIntegrityViolationException e) {
            // Two registrations with one email raced past the existence check; the unique constraint decided.
            throw AccountService.emailTaken();
        }
    }
}
