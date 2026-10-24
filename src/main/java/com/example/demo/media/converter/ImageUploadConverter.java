package com.example.demo.media.converter;

import com.example.demo.media.dto.CompleteUploadResponse;
import com.example.demo.media.dto.CreateUploadResponse;
import com.example.demo.media.entity.ImageUpload;
import org.springframework.stereotype.Component;

@Component
public class ImageUploadConverter {

    public CreateUploadResponse toCreateResponse(ImageUpload upload, String uploadUrl) {
        return CreateUploadResponse.builder()
            .id(upload.getId())
            .expiresAt(upload.getExpiresAt())
            .uploadUrl(uploadUrl)
            .build();
    }

    public CompleteUploadResponse toResponse(ImageUpload upload, String finalUrl) {
        return CompleteUploadResponse.builder()
            .id(upload.getId())
            .finalUrl(finalUrl)
            .build();
    }
}
