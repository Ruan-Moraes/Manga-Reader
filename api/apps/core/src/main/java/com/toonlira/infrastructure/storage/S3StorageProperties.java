package com.toonlira.infrastructure.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades de conexão do object storage compatível com S3 (AWS S3, Cloudflare R2, MinIO) — DT-44.
 */
@ConfigurationProperties("app.storage.s3")
public record S3StorageProperties(
        String endpoint,
        String publicBaseUrl,
        String region,
        String bucket,
        String accessKey,
        String secretKey,
        boolean pathStyleAccess,
        boolean autoCreateBucket
) {
}
