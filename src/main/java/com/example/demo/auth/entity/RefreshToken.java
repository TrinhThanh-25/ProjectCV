package com.example.demo.auth.entity;

import com.example.demo.common.validation.TimeOrder;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@TimeOrder(start = "createdAt", end = "expiresAt")
@TimeOrder(start = "createdAt", end = "usedAt", allowEqual = true)
@Table(name = "refresh_tokens")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false, updatable = false)
    @NotNull
    private RefreshSession session;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64, updatable = false)
    @NotNull
    @Pattern(regexp = "[0-9a-f]{64}")
    private String tokenHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    @NotNull
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    @NotNull
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;
}
