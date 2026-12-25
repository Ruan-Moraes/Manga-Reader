package com.toonlira.domain.media.valueobject;

/**
 * Metadados do arquivo armazenado no object storage (DT-44).
 */
public record StoredMedia(
        String key,
        String url,
        String contentType,
        long sizeBytes
) {
}
