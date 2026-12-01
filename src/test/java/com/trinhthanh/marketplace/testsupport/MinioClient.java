package com.trinhthanh.marketplace.testsupport;

import java.net.URI;
import java.util.List;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/** A test's own view of the MinIO bucket, separate from the application's client, to check what really landed. */
public final class MinioClient {

    private static final S3Client S3 = S3Client.builder()
            .endpointOverride(URI.create(MinioTestcontainer.CONTAINER.getS3URL()))
            .region(Region.US_EAST_1)
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(
                    MinioTestcontainer.CONTAINER.getUserName(), MinioTestcontainer.CONTAINER.getPassword())))
            .serviceConfiguration(
                    S3Configuration.builder().pathStyleAccessEnabled(true).build())
            .build();

    private MinioClient() {}

    /** The keys in the bucket that start with {@code prefix}. */
    public static List<String> keys(String prefix) {
        return S3
                .listObjectsV2(ListObjectsV2Request.builder()
                        .bucket(MinioTestcontainer.BUCKET)
                        .prefix(prefix)
                        .build())
                .contents()
                .stream()
                .map(object -> object.key())
                .toList();
    }

    /**
     * Writes an object with the test's own admin credentials, bypassing any presigned URL. For states a client cannot
     * reach through the API, such as a stored object whose length differs from the one its slot signed.
     */
    public static void put(String key, String contentType, byte[] bytes) {
        S3.putObject(
                PutObjectRequest.builder()
                        .bucket(MinioTestcontainer.BUCKET)
                        .key(key)
                        .contentType(contentType)
                        .build(),
                RequestBody.fromBytes(bytes));
    }

    /** The URL of an object in the bucket, as an anonymous client would address it. */
    public static String objectUrl(String key) {
        return MinioTestcontainer.CONTAINER.getS3URL() + "/" + MinioTestcontainer.BUCKET + "/" + key;
    }
}
