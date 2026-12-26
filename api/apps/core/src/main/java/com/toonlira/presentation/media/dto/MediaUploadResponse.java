package com.toonlira.presentation.media.dto;

import com.toonlira.domain.media.valueobject.StoredMedia;

/**
 * Payload retornado por {@code POST /api/media/upload} (DT-44).
 */
public record MediaUploadResponse(
        String key,
        String url,
        String contentType,
        long sizeBytes
) {
    public static MediaUploadResponse from(StoredMedia stored) {
        return new MediaUploadResponse(
                stored.key(),
                stored.url(),
                stored.contentType(),
                stored.sizeBytes()
        );
    }
}
