package com.example.demo.media.dto;

import java.time.Instant;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CreateUploadResponse {
    private Long id;
    private String uploadUrl;
    private Instant expiresAt;
}
