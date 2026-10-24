package com.example.demo.media.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "image_upload")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ImageUpload {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "staging_key", nullable = false, unique = true, length = 512)
    @NotBlank
    @Size(max = 512)
    private String stagingKey;

    @Column(name = "final_key", unique = true, length = 512)
    @Size(max = 512)
    private String finalKey;

    @Column(name = "content_type", nullable = false, length = 100)
    @NotBlank
    @Size(max = 100)
    private String contentType;

    @Column(name = "status", nullable = false, length = 30)
    @NotBlank
    @Size(max = 30)
    private String status;

    @Column(name = "expires_at", nullable = false)
    @NotNull
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @NotNull
    private Instant createdAt;
}
