package com.example.demo.testdata.media;

import com.example.demo.media.entity.ImageUpload;
import com.example.demo.media.enums.ImageUploadStatus;
import java.time.Instant;

public final class ImageUploadTestData {

    private ImageUploadTestData() {}

    public static ImageUpload image(Long id) {
        return image(id, 1L);
    }

    public static ImageUpload image(Long id, Long userId) {
        return ImageUpload.builder()
            .id(id)
            .stagingKey("staging/users/" + userId + "/" + id + ".png")
            .finalKey("images/" + id + ".png")
            .contentType("image/png")
            .status(ImageUploadStatus.COMPLETED.name())
            .expiresAt(Instant.parse("2999-01-01T00:00:00Z"))
            .createdAt(Instant.parse("2020-01-01T00:00:00Z"))
            .build();
    }
}
