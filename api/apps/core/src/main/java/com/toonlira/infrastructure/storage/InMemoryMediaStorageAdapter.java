package com.toonlira.infrastructure.storage;

import java.net.URI;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.toonlira.application.news.port.NewsCoverStoragePort;
import com.toonlira.application.shared.port.MediaStoragePort;
import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.domain.media.valueobject.StoredMedia;

/**
 * Adapter em memória para o perfil {@code test} — evita dependência de S3/MinIO
 * em testes de integração e suíte rápida sem containers (DT-44).
 */
@Component
@Profile("test")
public class InMemoryMediaStorageAdapter implements MediaStoragePort, NewsCoverStoragePort {
    private static final String BASE_URL = "https://cdn.test.toonlira.local/toonlira-media";

    private final Map<String, byte[]> objects = new ConcurrentHashMap<>();

    @Override
    public StoredMedia store(
            MediaScope scope,
            UUID ownerId,
            byte[] content,
            String contentType,
            String extension
    ) {
        String ownerSegment = ownerId != null ? ownerId.toString() : "system";
        String key = scope.getKeyPrefix() + "/" + ownerSegment + "/" + UUID.randomUUID() + "." + extension;
        objects.put(key, content.clone());
        return new StoredMedia(key, BASE_URL + "/" + key, contentType, content.length);
    }

    @Override
    public void delete(String key) {
        if (key != null) {
            objects.remove(key);
        }
    }

    @Override
    public URI store(String newsId, byte[] content, String contentType) {
        String safeId = (newsId == null || newsId.isBlank()) ? "draft" : newsId;
        String key = MediaScope.NEWS_COVER.getKeyPrefix() + "/" + safeId + "/" + UUID.randomUUID() + ".jpg";
        objects.put(key, content.clone());
        return URI.create(BASE_URL + "/" + key);
    }

    @Override
    public void delete(URI coverUri) {
        if (coverUri == null) {
            return;
        }
        String raw = coverUri.toString();
        String prefix = BASE_URL + "/";
        if (raw.startsWith(prefix)) {
            objects.remove(raw.substring(prefix.length()));
        }
    }

    public boolean containsKey(String key) {
        return objects.containsKey(key);
    }
}
