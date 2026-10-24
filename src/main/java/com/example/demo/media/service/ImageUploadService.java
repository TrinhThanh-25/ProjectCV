package com.example.demo.media.service;

import com.example.demo.media.dto.CompleteUploadResponse;
import com.example.demo.media.dto.CreateUploadRequest;
import com.example.demo.media.dto.CreateUploadResponse;

public interface ImageUploadService {

    CreateUploadResponse createImageUpload(Long userId, CreateUploadRequest request);

    CompleteUploadResponse completeImageUpload(Long userId, Long imageId);
}
