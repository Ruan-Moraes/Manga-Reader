package com.toonlira.application.media.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.shared.dto.ApiErrorCode;
import com.toonlira.shared.exception.BusinessRuleException;

/**
 * Valida payloads de upload por tamanho máximo do {@link MediaScope}, MIME permitido
 * e assinatura binária (magic bytes), bloqueando SVG/HTML/arquivos poliglotas (DT-44).
 */
@Component
public class MediaUploadValidator {
    private static final Map<String, String> EXTENSION_BY_MIME = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "image/avif", "avif"
    );

    private static final Set<String> AVIF_BRANDS = Set.of("avif", "avis", "mif1");

    private final MessageSource messageSource;

    public MediaUploadValidator() {
        this(null);
    }

    @Autowired
    public MediaUploadValidator(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    public record ValidatedMedia(String contentType, String extension, long sizeBytes) {
    }

    public ValidatedMedia validate(MediaScope scope, byte[] content, String declaredContentType) {
        if (content == null || content.length == 0) {
            throw new BusinessRuleException(
                    resolveMessage("media.file.empty", "O arquivo enviado está vazio."),
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }

        if (content.length > scope.getMaxBytes()) {
            long maxMb = scope.getMaxBytes() / (1024 * 1024);
            throw new BusinessRuleException(
                    resolveMessage(
                            "media.validation.tooLarge",
                            "O arquivo excede o tamanho máximo permitido de " + maxMb + " MB para " + scope.name() + ".",
                            maxMb,
                            scope.name()
                    ),
                    422,
                    ApiErrorCode.BUSINESS_RULE_VIOLATION
            );
        }

        String normalizedMime = normalizeMime(declaredContentType);
        String extension = EXTENSION_BY_MIME.get(normalizedMime);
        if (extension == null) {
            throw new BusinessRuleException(
                    resolveMessage(
                            "media.validation.unsupportedType",
                            "Formato de imagem não suportado. Use JPEG, PNG, WebP ou AVIF."
                    ),
                    422,
                    ApiErrorCode.BUSINESS_RULE_VIOLATION
            );
        }

        String detectedMime = detectMagicMime(content);
        if (!normalizedMime.equals(detectedMime)) {
            throw new BusinessRuleException(
                    resolveMessage(
                            "media.validation.mimeMismatch",
                            "O conteúdo binário do arquivo não corresponde ao formato declarado (" + normalizedMime + ").",
                            normalizedMime
                    ),
                    422,
                    ApiErrorCode.BUSINESS_RULE_VIOLATION
            );
        }

        return new ValidatedMedia(normalizedMime, extension, content.length);
    }

    private String resolveMessage(String key, String fallback, Object... args) {
        if (messageSource == null) {
            return fallback;
        }
        return messageSource.getMessage(key, args, fallback, LocaleContextHolder.getLocale());
    }

    private static String normalizeMime(String rawMime) {
        if (rawMime == null || rawMime.isBlank()) {
            return "";
        }
        String base = rawMime.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if ("image/jpg".equals(base)) {
            return "image/jpeg";
        }
        return base;
    }

    private static String detectMagicMime(byte[] bytes) {
        if (isPng(bytes)) {
            return "image/png";
        }
        if (isJpeg(bytes)) {
            return "image/jpeg";
        }
        if (isWebp(bytes)) {
            return "image/webp";
        }
        if (isAvif(bytes)) {
            return "image/avif";
        }
        return "";
    }

    private static boolean isJpeg(byte[] b) {
        return b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] b) {
        return b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 0x50
                && b[2] == 0x4E
                && b[3] == 0x47
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A;
    }

    private static boolean isWebp(byte[] b) {
        if (b.length < 12) {
            return false;
        }
        String riff = new String(b, 0, 4, StandardCharsets.US_ASCII);
        String webp = new String(b, 8, 4, StandardCharsets.US_ASCII);
        return "RIFF".equals(riff) && "WEBP".equals(webp);
    }

    private static boolean isAvif(byte[] b) {
        if (b.length < 12) {
            return false;
        }
        String ftyp = new String(b, 4, 4, StandardCharsets.US_ASCII);
        String brand = new String(b, 8, 4, StandardCharsets.US_ASCII);
        return "ftyp".equals(ftyp) && AVIF_BRANDS.contains(brand);
    }
}
