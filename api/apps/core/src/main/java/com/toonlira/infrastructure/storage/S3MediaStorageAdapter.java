package com.toonlira.infrastructure.storage;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.toonlira.application.news.port.NewsCoverStoragePort;
import com.toonlira.application.shared.port.MediaStoragePort;
import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.domain.media.valueobject.StoredMedia;

import jakarta.annotation.PreDestroy;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Adapter de object storage compatível com S3 (AWS S3, Cloudflare R2, MinIO) — DT-44.
 * <p>
 * Implementa {@link MediaStoragePort} e {@link NewsCoverStoragePort}.
 */
@Component
@Profile("!test")
public class S3MediaStorageAdapter implements MediaStoragePort, NewsCoverStoragePort {
    private static final Logger log = LoggerFactory.getLogger(S3MediaStorageAdapter.class);

    private final S3StorageProperties properties;
    private final S3Client s3Client;
    private final AtomicBoolean bucketReady = new AtomicBoolean(false);

    public S3MediaStorageAdapter(S3StorageProperties properties) {
        this.properties = properties;
        this.s3Client = buildClient(properties);
    }

    S3MediaStorageAdapter(S3StorageProperties properties, S3Client s3Client) {
        this.properties = properties;
        this.s3Client = s3Client;
    }

    @Override
    public StoredMedia store(
            MediaScope scope,
            UUID ownerId,
            byte[] content,
            String contentType,
            String extension
    ) {
        ensureBucketInitialized();

        String ownerSegment = ownerId != null ? ownerId.toString() : "system";
        String key = scope.getKeyPrefix() + "/" + ownerSegment + "/" + UUID.randomUUID() + "." + extension;

        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(contentType)
                .contentLength((long) content.length)
                .cacheControl("public, max-age=31536000, immutable")
                .build();

        s3Client.putObject(putRequest, RequestBody.fromBytes(content));

        String publicUrl = buildPublicUrl(key);
        return new StoredMedia(key, publicUrl, contentType, content.length);
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .build();
        s3Client.deleteObject(deleteRequest);
    }

    @Override
    public URI store(String newsId, byte[] content, String contentType) {
        ensureBucketInitialized();
        String safeNewsId = (newsId == null || newsId.isBlank()) ? "draft" : newsId;
        String ext = resolveExtension(contentType);
        String key = MediaScope.NEWS_COVER.getKeyPrefix() + "/" + safeNewsId + "/" + UUID.randomUUID() + "." + ext;

        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(contentType)
                .contentLength((long) content.length)
                .cacheControl("public, max-age=31536000, immutable")
                .build();

        s3Client.putObject(putRequest, RequestBody.fromBytes(content));
        return URI.create(buildPublicUrl(key));
    }

    @Override
    public void delete(URI coverUri) {
        if (coverUri == null) {
            return;
        }
        String raw = coverUri.toString();
        String base = trimTrailingSlash(properties.publicBaseUrl()) + "/";
        if (raw.startsWith(base)) {
            delete(raw.substring(base.length()));
        }
    }

    @PreDestroy
    public void close() {
        s3Client.close();
    }

    private void ensureBucketInitialized() {
        if (!properties.autoCreateBucket() || bucketReady.get()) {
            return;
        }
        synchronized (this) {
            if (bucketReady.get()) {
                return;
            }
            try {
                s3Client.headBucket(HeadBucketRequest.builder().bucket(properties.bucket()).build());
                bucketReady.set(true);
            } catch (NoSuchBucketException ex) {
                createPublicReadBucket();
                bucketReady.set(true);
            } catch (S3Exception ex) {
                if (ex.statusCode() == 404) {
                    createPublicReadBucket();
                    bucketReady.set(true);
                } else {
                    throw ex;
                }
            }
        }
    }

    private void createPublicReadBucket() {
        String bucket = properties.bucket();
        log.info("Criando bucket de mídia '{}' no object storage S3/MinIO...", bucket);
        s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        String policy = """
                {
                  "Version": "2012-10-17",
                  "Statement": [
                    {
                      "Effect": "Allow",
                      "Principal": "*",
                      "Action": ["s3:GetObject"],
                      "Resource": ["arn:aws:s3:::%s/*"]
                    }
                  ]
                }
                """.formatted(bucket);
        try {
            s3Client.putBucketPolicy(PutBucketPolicyRequest.builder()
                    .bucket(bucket)
                    .policy(policy)
                    .build());
        } catch (S3Exception ex) {
            log.warn("Política pública de leitura não pôde ser aplicada ao bucket '{}' (status {}): "
                    + "configure acesso público/CDN ou desative STORAGE_S3_AUTO_CREATE_BUCKET.",
                    bucket, ex.statusCode());
        }
    }

    private String buildPublicUrl(String key) {
        return trimTrailingSlash(properties.publicBaseUrl()) + "/" + key;
    }

    private static String trimTrailingSlash(String url) {
        if (url == null) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String resolveExtension(String contentType) {
        if (contentType == null) {
            return "bin";
        }
        return switch (contentType.toLowerCase()) {
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            case "image/avif" -> "avif";
            default -> "jpg";
        };
    }

    private static S3Client buildClient(S3StorageProperties properties) {
        var builder = S3Client.builder()
                .region(Region.of(properties.region() != null ? properties.region() : "us-east-1"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(
                                properties.accessKey() != null ? properties.accessKey() : "manga",
                                properties.secretKey() != null ? properties.secretKey() : "manga_secret"
                        )
                ))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(properties.pathStyleAccess())
                        .build());

        if (properties.endpoint() != null && !properties.endpoint().isBlank()) {
            builder.endpointOverride(URI.create(properties.endpoint()));
        }

        return builder.build();
    }
}
