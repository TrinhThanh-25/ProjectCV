package com.example.demo.storage.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aws.s3")
public record S3Properties(
    String region,
    String endpoint,
    String bucket,
    String accessKey,
    String secretKey,
    boolean pathStyleAccess,
    Duration presignedUrlExpiration
) {}
