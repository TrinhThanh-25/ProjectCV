package com.trinhthanh.marketplace.testsupport;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One MinIO container per JVM (testing.md#infrastructure), shared by every cached Spring context, like
 * {@link PostgresTestcontainer}. The application's own bucket provisioning creates the bucket and the {@code images/}
 * read policy at startup, the same code path as the {@code local} profile.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MinioTestcontainer {

    /** Chainguard's MinIO, pinned by digest: the official minio/minio images are no longer published. */
    public static final String IMAGE =
            "cgr.dev/chainguard/minio@sha256:fdbc0d5b977a24ad86a8525f49c6bec64fe869742f92b9009957e67f80729ae4";

    public static final String BUCKET = "marketplace-test";

    static final MinIOContainer CONTAINER =
            new MinIOContainer(DockerImageName.parse(IMAGE).asCompatibleSubstituteFor("minio/minio"));

    static {
        CONTAINER.start();
    }

    @Bean
    DynamicPropertyRegistrar minioProperties() {
        return registry -> {
            registry.add("marketplace.media.bucket", () -> BUCKET);
            registry.add("marketplace.media.s3.endpoint", CONTAINER::getS3URL);
            registry.add("marketplace.images.public-base-url", () -> CONTAINER.getS3URL() + "/" + BUCKET);
            registry.add("marketplace.media.s3.region", () -> "us-east-1");
            registry.add("marketplace.media.s3.access-key", CONTAINER::getUserName);
            registry.add("marketplace.media.s3.secret-key", CONTAINER::getPassword);
            registry.add("marketplace.media.s3.path-style-access", () -> "true");
            registry.add("marketplace.media.s3.provision-bucket", () -> "true");
        };
    }
}
