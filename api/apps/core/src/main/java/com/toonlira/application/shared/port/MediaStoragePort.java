package com.toonlira.application.shared.port;

import java.util.UUID;

import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.domain.media.valueobject.StoredMedia;

/**
 * Port agnóstico de object storage para ativos de mídia (AWS S3, Cloudflare R2, MinIO) — DT-44.
 */
public interface MediaStoragePort {
    StoredMedia store(MediaScope scope, UUID ownerId, byte[] content, String contentType, String extension);

    void delete(String key);
}
