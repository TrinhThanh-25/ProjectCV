package com.trinhthanh.marketplace.media.internal.integration;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/** {@link ImageStorage} on the AWS SDK v2 presigner. Built by {@code MediaStorageConfiguration}. */
public class S3ImageStorage implements ImageStorage {

    private final S3Presigner presigner;
    private final String bucket;

    public S3ImageStorage(S3Presigner presigner, String bucket) {
        this.presigner = presigner;
        this.bucket = bucket;
    }

    @Override
    public PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor) {
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .contentLength(sizeBytes)
                .build();
        PresignedPutObjectRequest presigned = presigner.presignPutObject(
                request -> request.signatureDuration(validFor).putObjectRequest(put));
        // Content-Type and Content-Length are what the client must send. The SDK signs them with the host header.
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", contentType);
        headers.put("Content-Length", Long.toString(sizeBytes));
        return new PresignedUpload(presigned.url().toString(), headers);
    }
}
