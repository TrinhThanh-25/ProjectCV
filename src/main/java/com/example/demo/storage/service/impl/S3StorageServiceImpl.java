package com.example.demo.storage.service.impl;

import com.example.demo.storage.config.S3Properties;
import com.example.demo.storage.service.S3StorageService;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.MetadataDirective;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@Service
@RequiredArgsConstructor
public class S3StorageServiceImpl implements S3StorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final S3Properties properties;

    @Override
    public String generateUploadUrl(String key, String contentType) {
        PutObjectRequest request = PutObjectRequest.builder()
            .bucket(properties.bucket())
            .key(key)
            .contentType(contentType)
            .build();

        PutObjectPresignRequest presignRequest =
            PutObjectPresignRequest.builder()
                .putObjectRequest(request)
                .signatureDuration(properties.presignedUrlExpiration())
                .build();

        return s3Presigner
            .presignPutObject(presignRequest)
            .url()
            .toExternalForm();
    }

    @Override
    public HeadObjectResponse getObjectMetadata(String key) {
        return s3Client.headObject(
            HeadObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .build()
        );
    }

    @Override
    public ResponseInputStream<GetObjectResponse> getObject(String key, String etag) {
        return s3Client.getObject(
            GetObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .ifMatch(etag)
                .build()
        );
    }

    @Override
    public void copyObject(String sourceKey, String destinationKey, String etag, String contentType) {
        // Do not carry client-controlled metadata, encoding or disposition to the final object.
        s3Client.copyObject(
            CopyObjectRequest.builder()
                .sourceBucket(properties.bucket())
                .sourceKey(sourceKey)
                .destinationBucket(properties.bucket())
                .destinationKey(destinationKey)
                .copySourceIfMatch(etag)
                .metadataDirective(MetadataDirective.REPLACE)
                .contentType(contentType)
                .contentDisposition("inline")
                .build()
        );
    }

    @Override
    public void deleteObject(String key) {
        s3Client.deleteObject(
            DeleteObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .build()
        );
    }

    @Override
    public String generateDownloadUrl(String key) {
        GetObjectRequest request = GetObjectRequest.builder()
            .bucket(properties.bucket())
            .key(key)
            .build();

        GetObjectPresignRequest presignRequest =
            GetObjectPresignRequest.builder()
                .getObjectRequest(request)
                .signatureDuration(Duration.ofMinutes(10))
                .build();

        return s3Presigner
            .presignGetObject(presignRequest)
            .url()
            .toExternalForm();
    }
}
