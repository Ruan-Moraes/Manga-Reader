package com.toonlira.infrastructure.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.domain.media.valueobject.StoredMedia;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@DisplayName("S3MediaStorageAdapter")
class S3MediaStorageAdapterTest {

    @Test
    @DisplayName("Cria bucket público automaticamente quando ausente e publica objeto com URL canônica")
    void autoCreatesBucketAndStoresObject() {
        S3Client s3Client = mock(S3Client.class);
        when(s3Client.headBucket(any(HeadBucketRequest.class)))
                .thenThrow(NoSuchBucketException.builder().message("missing").build());

        S3StorageProperties props = new S3StorageProperties(
                "http://localhost:9000",
                "http://localhost:9000/toonlira-media/",
                "us-east-1",
                "toonlira-media",
                "manga",
                "manga_secret",
                true,
                true
        );

        S3MediaStorageAdapter adapter = new S3MediaStorageAdapter(props, s3Client);
        UUID ownerId = UUID.randomUUID();
        byte[] payload = new byte[]{1, 2, 3, 4};

        StoredMedia stored = adapter.store(MediaScope.TITLE_COVER, ownerId, payload, "image/webp", "webp");

        verify(s3Client).createBucket(any(CreateBucketRequest.class));
        verify(s3Client).putBucketPolicy(any(PutBucketPolicyRequest.class));

        ArgumentCaptor<PutObjectRequest> putCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(putCaptor.capture(), any(RequestBody.class));
        assertThat(putCaptor.getValue().bucket()).isEqualTo("toonlira-media");
        assertThat(putCaptor.getValue().contentType()).isEqualTo("image/webp");
        assertThat(stored.key()).startsWith("titles/covers/" + ownerId + "/").endsWith(".webp");
        assertThat(stored.url()).isEqualTo("http://localhost:9000/toonlira-media/" + stored.key());

        URI newsUri = adapter.store("news-1", payload, "image/png");
        assertThat(newsUri.toString()).startsWith("http://localhost:9000/toonlira-media/news/covers/news-1/");

        adapter.delete(newsUri);
        verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
    }
}
