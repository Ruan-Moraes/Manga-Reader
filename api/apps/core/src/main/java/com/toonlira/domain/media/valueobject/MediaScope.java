package com.toonlira.domain.media.valueobject;

import java.util.Locale;

import com.toonlira.shared.dto.ApiErrorCode;
import com.toonlira.shared.exception.BusinessRuleException;

/**
 * Escopos de upload de mídia suportados pela plataforma (DT-44).
 * <p>
 * Define limite máximo em bytes, prefixo canônico de chave no bucket S3
 * e se o escopo exige papel editorial ({@code ADMIN} ou {@code MODERATOR}).
 */
public enum MediaScope {
    AVATAR(2L * 1024 * 1024, false, "avatars"),
    TITLE_COVER(5L * 1024 * 1024, true, "titles/covers"),
    CHAPTER_PAGE(10L * 1024 * 1024, true, "chapters/pages"),
    NEWS_COVER(5L * 1024 * 1024, true, "news/covers"),
    GROUP_MEDIA(5L * 1024 * 1024, false, "groups/media"),
    EVENT_MEDIA(5L * 1024 * 1024, true, "events/media"),
    AUTHOR_PHOTO(2L * 1024 * 1024, true, "authors/photos"),
    PUBLISHER_LOGO(2L * 1024 * 1024, true, "publishers/logos");

    private final long maxBytes;
    private final boolean editorialOnly;
    private final String keyPrefix;

    MediaScope(long maxBytes, boolean editorialOnly, String keyPrefix) {
        this.maxBytes = maxBytes;
        this.editorialOnly = editorialOnly;
        this.keyPrefix = keyPrefix;
    }

    public long getMaxBytes() {
        return maxBytes;
    }

    public boolean isEditorialOnly() {
        return editorialOnly;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public static MediaScope fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException(
                    "Escopo de mídia é obrigatório.",
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }

        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        try {
            return MediaScope.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException(
                    "Escopo de mídia inválido: " + raw,
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }
    }
}
