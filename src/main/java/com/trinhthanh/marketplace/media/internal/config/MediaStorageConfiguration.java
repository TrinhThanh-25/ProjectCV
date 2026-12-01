package com.trinhthanh.marketplace.media.internal.config;

import com.trinhthanh.marketplace.media.internal.integration.BucketProvisioner;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.integration.S3ImageStorage;
import com.trinhthanh.marketplace.media.internal.service.PendingImageSettings;
import com.trinhthanh.marketplace.media.internal.service.ProcessingPermits;
import com.trinhthanh.marketplace.media.internal.service.UploadSlotSettings;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.net.URI;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Builds the S3 clients. It performs no business operation (architecture.md rule 18). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MediaProperties.class)
class MediaStorageConfiguration {

    @Bean(destroyMethod = "close")
    S3Client s3Client(MediaProperties properties) {
        MediaProperties.S3 s3 = properties.s3();
        var builder = S3Client.builder()
                .region(Region.of(s3.region()))
                .credentialsProvider(credentials(s3))
                .forcePathStyle(s3.pathStyleAccess())
                .overrideConfiguration(timeouts(s3));
        if (s3.endpoint() != null) {
            builder.endpointOverride(URI.create(s3.endpoint()));
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    S3Presigner s3Presigner(MediaProperties properties) {
        MediaProperties.S3 s3 = properties.s3();
        var builder = S3Presigner.builder()
                .region(Region.of(s3.region()))
                .credentialsProvider(credentials(s3))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(s3.pathStyleAccess())
                        .build());
        if (s3.endpoint() != null) {
            builder.endpointOverride(URI.create(s3.endpoint()));
        }
        return builder.build();
    }

    /** Every S3 call has a deadline (security.md#outbound-calls). */
    private static ClientOverrideConfiguration timeouts(MediaProperties.S3 s3) {
        return ClientOverrideConfiguration.builder()
                .apiCallTimeout(s3.apiCallTimeout())
                .apiCallAttemptTimeout(s3.apiCallAttemptTimeout())
                .build();
    }

    /** A static key for MinIO. Without one (prod) the default chain finds the instance role. */
    private static AwsCredentialsProvider credentials(MediaProperties.S3 s3) {
        if (s3.accessKey() != null && s3.secretKey() != null) {
            return StaticCredentialsProvider.create(AwsBasicCredentials.create(s3.accessKey(), s3.secretKey()));
        }
        return DefaultCredentialsProvider.builder().build();
    }

    @Bean
    ProcessingPermits processingPermits(MediaProperties properties) {
        return new ProcessingPermits(
                properties.processing().maxConcurrent(), properties.processing().permitWait());
    }

    @Bean
    ImageStorage imageStorage(S3Presigner presigner, S3Client s3, MediaProperties properties) {
        return new S3ImageStorage(presigner, s3, properties.bucket());
    }

    @Bean
    ImageUrls imageUrls(MediaProperties properties) {
        return new ImageUrls(properties.publicBaseUrl());
    }

    @Bean
    BucketProvisioner bucketProvisioner(S3Client s3, MediaProperties properties) {
        return new BucketProvisioner(s3, properties.bucket(), properties.s3().provisionBucket());
    }

    @Bean
    UploadSlotSettings uploadSlotSettings(MediaProperties properties) {
        return new UploadSlotSettings(properties.presignTtl(), properties.maxPending());
    }

    @Bean
    PendingImageSettings pendingImageSettings(MediaProperties properties) {
        return new PendingImageSettings(properties.pendingTtl());
    }
}
