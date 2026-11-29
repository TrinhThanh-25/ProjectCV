package com.example.demo.auth.converter;

import com.example.demo.auth.dto.response.SessionResponse;
import com.example.demo.auth.entity.RefreshSession;
import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.response.PageResponse;
import java.util.UUID;
import org.springframework.data.domain.Page;

public final class RefreshSessionConverter {
    private RefreshSessionConverter() {}

    public static PageResponse<SessionResponse> toResponse(Page<RefreshSession> sessions, UUID currentId) {
        return PageConverter.toResponse(sessions, sessions.getContent().stream()
            .map(session -> new SessionResponse(session.getId(), session.getCreatedAt(),
                session.getExpiresAt(), session.getId().equals(currentId)))
            .toList());
    }
}
