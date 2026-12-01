package com.trinhthanh.marketplace.media.internal.integration;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

/**
 * Creates the bucket and lets anyone read {@code images/} in it, the way CloudFront serves that prefix in {@code prod}.
 * Only for MinIO (local and tests): {@code marketplace.media.s3.provision-bucket} is off elsewhere, where the bucket belongs to
 * {@code production-deploy}. {@code pending/} stays private.
 */
public class BucketProvisioner implements ApplicationRunner {

    private final S3Client s3;
    private final String bucket;
    private final boolean enabled;

    /** Built by {@code MediaStorageConfiguration}; {@code enabled} is {@code marketplace.media.s3.provision-bucket}. */
    public BucketProvisioner(S3Client s3, String bucket, boolean enabled) {
        this.s3 = s3;
        this.bucket = bucket;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        try {
            s3.headBucket(request -> request.bucket(bucket));
        } catch (NoSuchBucketException e) {
            s3.createBucket(request -> request.bucket(bucket));
        }
        s3.putBucketPolicy(request -> request.bucket(bucket).policy(publicReadOfImages(bucket)));
    }

    private static String publicReadOfImages(String bucket) {
        return """
                {"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":"*","Action":["s3:GetObject"],\
                "Resource":["arn:aws:s3:::%s/images/*"]}]}""".formatted(bucket);
    }
}
