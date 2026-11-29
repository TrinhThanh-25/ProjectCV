package com.example.demo.auth.job;

import com.example.demo.auth.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Database-only, idempotent cleanup; active-session token history is retained. */
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "security.jwt.refresh.cleanup-enabled", havingValue = "true", matchIfMissing = true)
public class RefreshTokenCleanupJob {
    private final RefreshTokenService refreshTokenService;

    @Scheduled(cron = "${security.jwt.refresh.cleanup-cron:0 0 * * * *}")
    public void deleteExpiredSessions() {
        refreshTokenService.deleteExpiredSessions();
    }
}
