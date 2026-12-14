package com.trinhthanh.marketplace.identity.internal.service.session;

import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.SessionRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The sessions list. */
@Service
@Transactional(readOnly = true)
public class SessionQueryService {

    private final SessionRepository sessions;
    private final Clock clock;

    public SessionQueryService(SessionRepository sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    /** The caller's active Sessions, the most recently used first. */
    public List<SessionView> activeSessions(UserId userId, SessionId current) {
        return sessions.findActive(userId.value(), clock.instant()).stream()
                .map(session -> new SessionView(
                        session.getId(),
                        session.getCreatedAt(),
                        session.getLastUsedAt(),
                        session.getUserAgent(),
                        session.getId().equals(current.value())))
                .toList();
    }
}
