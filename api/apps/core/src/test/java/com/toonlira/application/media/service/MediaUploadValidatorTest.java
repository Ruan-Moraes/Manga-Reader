package com.toonlira.application.media.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.shared.exception.BusinessRuleException;

@DisplayName("MediaUploadValidator")
class MediaUploadValidatorTest {

    private final MediaUploadValidator validator = new MediaUploadValidator();

    private static byte[] validPng() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01};
    }

    private static byte[] validJpeg() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    }

    private static byte[] validWebp() {
        byte[] header = new byte[16];
        System.arraycopy("RIFF".getBytes(StandardCharsets.US_ASCII), 0, header, 0, 4);
        System.arraycopy("WEBP".getBytes(StandardCharsets.US_ASCII), 0, header, 8, 4);
        return header;
    }

    private static byte[] validAvif() {
        byte[] header = new byte[16];
        System.arraycopy("ftypavif".getBytes(StandardCharsets.US_ASCII), 0, header, 4, 8);
        return header;
    }

    @Test
    @DisplayName("Aceita PNG, JPEG, WebP e AVIF com magic bytes correspondentes")
    void acceptsValidImageFormats() {
        assertThat(validator.validate(MediaScope.AVATAR, validPng(), "image/png").extension()).isEqualTo("png");
        assertThat(validator.validate(MediaScope.TITLE_COVER, validJpeg(), "image/jpeg").extension()).isEqualTo("jpg");
        assertThat(validator.validate(MediaScope.CHAPTER_PAGE, validWebp(), "image/webp").extension()).isEqualTo("webp");
        assertThat(validator.validate(MediaScope.NEWS_COVER, validAvif(), "image/avif").extension()).isEqualTo("avif");
    }

    @Test
    @DisplayName("Rejeita SVG/HTML ou arquivo poliglota cujo binário não bate com o MIME declarado")
    void rejectsSvgAndPolyglotMismatch() {
        byte[] svgPayload = "<svg onload='alert(1)'></svg>".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> validator.validate(MediaScope.AVATAR, svgPayload, "image/svg+xml"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Formato de imagem não suportado");

        assertThatThrownBy(() -> validator.validate(MediaScope.AVATAR, svgPayload, "image/png"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("conteúdo binário");
    }

    @Test
    @DisplayName("Rejeita payload vazio ou acima do limite do escopo")
    void rejectsEmptyOrOversizedPayload() {
        assertThatThrownBy(() -> validator.validate(MediaScope.AVATAR, new byte[0], "image/png"))
                .isInstanceOf(BusinessRuleException.class);

        byte[] oversizedAvatar = new byte[(int) MediaScope.AVATAR.getMaxBytes() + 1];
        System.arraycopy(validPng(), 0, oversizedAvatar, 0, validPng().length);

        assertThatThrownBy(() -> validator.validate(MediaScope.AVATAR, oversizedAvatar, "image/png"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("2 MB");
    }
}
