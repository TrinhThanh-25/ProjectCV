package com.trinhthanh.marketplace.media.internal.config;

import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration of the media module (media-upload spec, Configuration): the bucket, the S3 connection and how long an
 * upload slot lives. Credentials are absent in {@code prod}, where the instance role supplies them.
 *
 * @param bucket the one bucket: raw uploads under {@code pending/}, the stored sizes under {@code images/}
 * @param presignTtl how long a presigned PUT URL stays valid
 * @param pendingTtl how long a PENDING Image may live before the job discards it
 * @param maxPending how many PENDING Images one User may hold before a slot request is refused (a soft cap)
 * @param processing the cap on concurrent Confirms
 * @param publicBaseUrl where {@code images/} is served publicly: CloudFront in {@code prod}, MinIO elsewhere
 */
@Validated
@ConfigurationProperties("marketplace.media")
public record MediaProperties(
        String bucket,
        @NotBlank String publicBaseUrl,
        @DefaultValue("PT15M") Duration presignTtl,
        @DefaultValue("PT24H") Duration pendingTtl,
        @DefaultValue("20") int maxPending,
        @DefaultValue S3 s3,
        @DefaultValue Processing processing) {

    /**
     * How many Confirms process at once.
     *
     * @param maxConcurrent how many Confirms may decode and encode at the same time
     * @param permitWait how long a Confirm waits for a free permit before it is told to retry
     */
    public record Processing(
            @DefaultValue("2") int maxConcurrent,
            @DefaultValue("PT10S") Duration permitWait) {
        public Processing {
            if (maxConcurrent < 1) {
                throw new IllegalArgumentException("marketplace.media.processing.max-concurrent must be at least 1");
            }
            if (permitWait.isNegative()) {
                throw new IllegalArgumentException("marketplace.media.processing.permit-wait must not be negative");
            }
        }
    }

    /**
     * The S3 connection.
     *
     * @param endpoint the S3 endpoint, set for MinIO and unset for AWS
     * @param region the AWS region
     * @param accessKey a static access key, set for MinIO and unset for AWS (the default provider chain applies)
     * @param secretKey the secret of {@code accessKey}
     * @param pathStyleAccess path-style addressing, which MinIO needs
     * @param provisionBucket create the bucket and its {@code images/} read policy at startup, for MinIO only
     * @param apiCallTimeout the longest one S3 call may take in all, retries included
     * @param apiCallAttemptTimeout the longest one attempt of an S3 call may take (connect and read)
     */
    public record S3(
            @Nullable String endpoint,
            @DefaultValue("ap-southeast-1") String region,
            @Nullable String accessKey,
            @Nullable String secretKey,
            boolean pathStyleAccess,
            boolean provisionBucket,
            @DefaultValue("PT30S") Duration apiCallTimeout,
            @DefaultValue("PT10S") Duration apiCallAttemptTimeout) {}

    public MediaProperties {
        if (presignTtl.isNegative() || presignTtl.isZero()) {
            throw new IllegalArgumentException("marketplace.media.presign-ttl must be positive");
        }
        if (pendingTtl.isNegative() || pendingTtl.isZero()) {
            throw new IllegalArgumentException("marketplace.media.pending-ttl must be positive");
        }
        if (maxPending < 1) {
            throw new IllegalArgumentException("marketplace.media.max-pending must be at least 1");
        }
    }
}
