package com.example.demo.auth.oauth2.entity;

import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(
    name = "social_accounts",
    uniqueConstraints = { @UniqueConstraint(columnNames = { "provider", "provider_user_id" }) }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class SocialAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider")
    @NotNull
    private SocialProvider provider;

    @Column(name = "provider_user_id")
    @NotBlank
    @Size(max = 255)
    private String providerUserId;

    @Column(name = "provider_email")
    @Email
    @Size(max = 255)
    private String providerEmail;

    @Column(name = "linked_at", updatable = false)
    @NotNull
    @PastOrPresent
    private Instant linkedAt;

    @Column(name = "last_login_at")
    @NotNull
    @PastOrPresent
    private Instant lastLoginAt;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @NotNull
    private User user;
}
