package com.example.demo.media.service;

import com.example.demo.media.dto.CompleteUploadResponse;
import com.example.demo.media.entity.ImageUpload;
import java.util.List;

public interface ImageReferenceService {

    ImageUpload getImageUploadEntity(Long userId, Long imageId);

    List<ImageUpload> getImageUploadEntities(Long userId, List<Long> imageIds);

    CompleteUploadResponse getImageDownload(Long imageId);
}
