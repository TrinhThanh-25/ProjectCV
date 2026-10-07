package com.example.demo.media.service;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.media.converter.MediaAssetConverter;
import com.example.demo.media.dto.request.MediaAssetRequest;
import com.example.demo.media.dto.response.MediaAssetResponse;
import com.example.demo.media.entity.MediaAsset;
import com.example.demo.media.repository.MediaAssetRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserAccountService;
import org.springframework.stereotype.Service;

@Service
public class MediaServiceImpl implements MediaService {
    private final MediaAssetRepository mediaAssetRepository;
    private final UserAccountService userAccountService;
    private final MediaAssetConverter mediaAssetConverter;

    public MediaServiceImpl(
            MediaAssetRepository mediaAssetRepository,
            UserAccountService userAccountService,
            MediaAssetConverter mediaAssetConverter) {
        this.mediaAssetRepository = mediaAssetRepository;
        this.userAccountService = userAccountService;
        this.mediaAssetConverter = mediaAssetConverter;
    }

    @Override
    public MediaAssetResponse createMediaAsset(
            Long userId,
            MediaAssetRequest mediaAssetRequest) {
        User user = userAccountService.getRequiredUser(userId);
        MediaAsset mediaAsset = mediaAssetConverter.toEntity(mediaAssetRequest);
        mediaAsset.setUser(user);
        mediaAsset = mediaAssetRepository.save(mediaAsset);
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    public MediaAssetResponse getMediaAsset(Long id) {
        MediaAsset mediaAsset = mediaAssetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Media asset not found"));
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    public MediaAssetResponse updateMediaAsset(
            Long userId,
            Long id,
            MediaAssetRequest mediaAssetRequest) {
        MediaAsset mediaAsset = mediaAssetRepository.findByUserIdAndId(userId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Media asset not found"));
        mediaAssetConverter.updateEntity(mediaAssetRequest, mediaAsset);
        mediaAsset = mediaAssetRepository.save(mediaAsset);
        return mediaAssetConverter.toResponse(mediaAsset);
    }

    @Override
    public void deleteMediaAsset(Long userId, Long id) {
        MediaAsset mediaAsset = mediaAssetRepository.findByUserIdAndId(userId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Media asset not found"));
        mediaAssetRepository.delete(mediaAsset);
    }
}
