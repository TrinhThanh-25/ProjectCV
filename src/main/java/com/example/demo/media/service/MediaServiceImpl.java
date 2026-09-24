package com.example.demo.media.service;

import com.example.demo.media.converter.MediaAssetConverter;
import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.entity.MediaAsset;
import com.example.demo.media.repository.MediaAssetRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MediaServiceImpl implements MediaService {
    private final MediaAssetRepository mediaAssetRepository;
    private final MediaAssetConverter mediaAssetConverter;

    public MediaServiceImpl(
            MediaAssetRepository mediaAssetRepository,
            MediaAssetConverter mediaAssetConverter) {
        this.mediaAssetRepository = mediaAssetRepository;
        this.mediaAssetConverter = mediaAssetConverter;
    }

    @Override
    @Transactional
    public MediaAssetResponse createMediaAsset(MediaAssetRequest mediaAssetRequest) {
        MediaAsset mediaAsset = mediaAssetConverter.toEntity(mediaAssetRequest);
        mediaAsset = mediaAssetRepository.save(mediaAsset);
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    public MediaAssetResponse getMediaAssetById(Long id) {
        MediaAsset mediaAsset = mediaAssetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Media asset not found"));
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    @Transactional
    public MediaAssetResponse updateMediaAsset(Long id, MediaAssetRequest mediaAssetRequest) {
        MediaAsset mediaAsset = mediaAssetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Media asset not found"));
        mediaAssetConverter.updateEntity(mediaAssetRequest, mediaAsset);
        mediaAsset = mediaAssetRepository.save(mediaAsset);
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    @Transactional
    public void deleteMediaAsset(Long id) {
        MediaAsset mediaAsset = mediaAssetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Media asset not found"));
        mediaAssetRepository.delete(mediaAsset);
    }
}
