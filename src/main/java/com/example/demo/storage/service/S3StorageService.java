package com.example.demo.storage.service;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

public interface S3StorageService {

    String generateUploadUrl(String key, String contentType);

    HeadObjectResponse getObjectMetadata(String key);

    ResponseInputStream<GetObjectResponse> getObject(String key, String etag);

    void copyObject(String sourceKey, String destinationKey, String etag, String contentType);

    void deleteObject(String key);

    String generateDownloadUrl(String key);
}
