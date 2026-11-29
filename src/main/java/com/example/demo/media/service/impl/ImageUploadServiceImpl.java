package com.example.demo.media.service.impl;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.DataConsistencyException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.media.converter.ImageUploadConverter;
import com.example.demo.media.dto.CompleteUploadResponse;
import com.example.demo.media.dto.CreateUploadRequest;
import com.example.demo.media.dto.CreateUploadResponse;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.media.enums.ImageUploadStatus;
import com.example.demo.media.exception.ImageUploadExpiredException;
import com.example.demo.media.exception.InvalidImageUploadException;
import com.example.demo.media.repository.ImageUploadRepository;
import com.example.demo.media.service.ImageUploadService;
import com.example.demo.media.validator.ImageUploadValidator;
import com.example.demo.storage.config.S3Properties;
import com.example.demo.storage.service.S3StorageService;
import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImageUploadServiceImpl implements ImageUploadService {

    private final ImageUploadRepository imageUploadRepository;
    private final S3StorageService storageService;
    private final S3Properties s3Properties;
    private final ImageUploadValidator validator;
    private final ImageUploadConverter converter;

    @Override
    @Transactional
    public CreateUploadResponse createImageUpload(Long userId, CreateUploadRequest request) {
        validator.validateRequest(request.getContentType());
        Instant now = Instant.now();
        ImageUpload upload = ImageUpload.builder()
            .stagingKey("staging/users/" + userId + "/" + UUID.randomUUID())
            .contentType(request.getContentType())
            .status(ImageUploadStatus.PENDING.name())
            .createdAt(now)
            .expiresAt(now.plus(s3Properties.presignedUrlExpiration()))
            .build();
        String uploadUrl = storageService.generateUploadUrl(upload.getStagingKey(), upload.getContentType());
        imageUploadRepository.save(upload);
        return converter.toCreateResponse(upload, uploadUrl);
    }

    @Override
    @Transactional(noRollbackFor = ImageUploadExpiredException.class)
    public CompleteUploadResponse completeImageUpload(Long userId, Long imageId) {
        ImageUpload upload = getImageUploadForUpdate(imageId);
        validator.validateOwner(upload, userId);
        if (ImageUploadStatus.COMPLETED.name().equals(upload.getStatus())) {
            return buildResponse(upload);
        }
        if (ImageUploadStatus.EXPIRED.name().equals(upload.getStatus())) {
            throw new ImageUploadExpiredException();
        }
        if (!ImageUploadStatus.PENDING.name().equals(upload.getStatus())) {
            throw new BusinessConflictException("Image upload cannot be completed in its current status");
        }
        expireIfNecessary(upload);
        try {
            completeStagingUpload(upload);
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                throw new InvalidImageUploadException("Uploaded image was not found in storage", exception);
            }
            if (exception.statusCode() == 412) {
                throw new BusinessConflictException("Uploaded image changed during completion; retry the request");
            }
            throw exception;
        }
        return buildResponse(upload);
    }

    private ImageUpload getImageUploadForUpdate(Long imageId) {
        return imageUploadRepository.findForUpdateById(imageId)
            .orElseThrow(() -> new ResourceNotFoundException("Image upload not found"));
    }

    private void completeStagingUpload(ImageUpload upload) {
        HeadObjectResponse metadata = storageService.getObjectMetadata(upload.getStagingKey());
        validator.validateMetadata(upload, metadata);
        validateStoredImage(upload, metadata.eTag());
        expireIfNecessary(upload);
        String finalKey = "images/" + upload.getStagingKey().substring("staging/".length());
        storageService.copyObject(upload.getStagingKey(), finalKey, metadata.eTag(), upload.getContentType());
        upload.setFinalKey(finalKey);
        upload.setStatus(ImageUploadStatus.COMPLETED.name());
        imageUploadRepository.saveAndFlush(upload);
        deleteStagingAfterCommit(upload.getStagingKey());
    }

    private void validateStoredImage(ImageUpload upload, String etag) {
        try (ResponseInputStream<GetObjectResponse> stream = storageService.getObject(
            upload.getStagingKey(), etag
        )) {
            validator.validateImage(stream, upload.getContentType());
        } catch (IOException exception) {
            throw new DataConsistencyException("Could not read uploaded image", exception);
        }
    }

    private void expireIfNecessary(ImageUpload upload) {
        if (upload.getExpiresAt().isAfter(Instant.now())) {
            return;
        }
        upload.setStatus(ImageUploadStatus.EXPIRED.name());
        imageUploadRepository.saveAndFlush(upload);
        deleteStagingAfterCommit(upload.getStagingKey());
        throw new ImageUploadExpiredException();
    }

    private CompleteUploadResponse buildResponse(ImageUpload upload) {
        validator.validateReady(upload);
        return converter.toResponse(upload, storageService.generateDownloadUrl(upload.getFinalKey()));
    }

    private void deleteStagingAfterCommit(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    storageService.deleteObject(key);
                } catch (RuntimeException exception) {
                    log.warn("Could not delete staging object {} after commit", key, exception);
                }
            }
        });
    }
}
