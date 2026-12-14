package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionQueryService;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.identity.internal.web.buyer.response.SessionResponse;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Sessions: list them, revoke one, or revoke all the others. */
@RestController
@RequestMapping("/api/v1/me/sessions")
class SessionController {

    private final SessionQueryService queries;
    private final SessionService sessions;
    private final CurrentUserApi currentUser;

    SessionController(SessionQueryService queries, SessionService sessions, CurrentUserApi currentUser) {
        this.queries = queries;
        this.sessions = sessions;
        this.currentUser = currentUser;
    }

    @GetMapping
    List<SessionResponse> list() {
        return queries.activeSessions(currentUser.id(), currentUser.sessionId()).stream()
                .map(SessionResponse::from)
                .toList();
    }

    /** A Session that is unknown or another user's is 404 in both cases (security.md#authorization). */
    @DeleteMapping("/{id}")
    ResponseEntity<Void> revoke(@PathVariable UUID id) {
        if (!sessions.revokeOwned(currentUser.id(), new SessionId(id))) {
            throw new ResourceNotFoundException(
                    IdentityErrorCode.IDENTITY_SESSION_NOT_FOUND,
                    IdentityErrorCode.IDENTITY_SESSION_NOT_FOUND.description());
        }
        ResponseEntity.HeadersBuilder<?> response = ResponseEntity.noContent();
        if (id.equals(currentUser.sessionId().value())) {
            // Revoking the current Session is a logout, so the cookie goes too.
            response.header(HttpHeaders.SET_COOKIE, RefreshCookies.clear());
        }
        return response.build();
    }

    @DeleteMapping
    ResponseEntity<Void> revokeOthers() {
        sessions.revokeAllExcept(currentUser.id(), currentUser.sessionId());
        return ResponseEntity.noContent().build();
    }
}
