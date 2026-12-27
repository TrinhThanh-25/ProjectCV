package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.service.auth.AuthRateLimit;
import com.trinhthanh.marketplace.platform.api.NamedLimitApi;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import org.springframework.stereotype.Component;

/**
 * The limits on sending Verification codes (security.md#abuse-protection). The code sent at register counts toward the
 * per-IP limit and the per-User limits, so a new User cannot ask for another one straight away.
 */
@Component
public class VerificationSendLimits {

    private final NamedLimitApi ip;
    private final NamedLimitApi userMinute;
    private final NamedLimitApi userHour;

    VerificationSendLimits(RateLimitApi rateLimits) {
        this.ip = rateLimits.limit(AuthRateLimit.VERIFICATION_SEND_IP.configName());
        this.userMinute = rateLimits.limit(AuthRateLimit.VERIFICATION_SEND_USER_MINUTE.configName());
        this.userHour = rateLimits.limit(AuthRateLimit.VERIFICATION_SEND_USER_HOUR.configName());
    }

    /** Counts one send for the client address. */
    public void checkIp(String clientIp) {
        ip.take(clientIp);
    }

    /** Counts one send for the User, against both the per-minute and the per-hour limit. */
    public void checkUser(UserId userId) {
        String key = userId.value().toString();
        userMinute.take(key);
        userHour.take(key);
    }
}
