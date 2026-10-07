package com.example.demo.media.service;

import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;

public interface MediaService {
    MediaAssetResponse createMediaAsset(Long userId, MediaAssetRequest mediaAssetRequest);

    MediaAssetResponse getMediaAsset(Long id);

    MediaAssetResponse updateMediaAsset(
            Long userId,
            Long id,
            MediaAssetRequest mediaAssetRequest);

    void deleteMediaAsset(Long userId, Long id);
}
