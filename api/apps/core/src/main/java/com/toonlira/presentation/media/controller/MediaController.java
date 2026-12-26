package com.toonlira.presentation.media.controller;

import java.io.IOException;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.toonlira.application.media.usecase.DeleteMediaUseCase;
import com.toonlira.application.media.usecase.UploadMediaUseCase;
import com.toonlira.domain.media.valueobject.StoredMedia;
import com.toonlira.presentation.media.dto.MediaUploadResponse;
import com.toonlira.shared.dto.ApiErrorCode;
import com.toonlira.shared.dto.ApiResponse;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.web.CurrentUserId;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Endpoint autenticado de upload e remoção compensatória de imagens para object storage (DT-44).
 */
@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
@Tag(name = "Media", description = "Upload e armazenamento de imagens (S3 / R2 / MinIO)")
public class MediaController {
    private final UploadMediaUseCase uploadMediaUseCase;
    private final ObjectProvider<DeleteMediaUseCase> deleteMediaUseCaseProvider;
    private final MessageSource messageSource;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Enviar imagem para object storage", description = "Valida tamanho, MIME e magic bytes por escopo e armazena no S3/MinIO")
    public ResponseEntity<ApiResponse<MediaUploadResponse>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("scope") String scope,
            @CurrentUserId UUID userId
    ) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException(
                    resolveMessage("media.file.empty", "O arquivo enviado está vazio."),
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BusinessRuleException(
                    resolveMessage("media.file.unreadable", "Não foi possível ler o arquivo enviado."),
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }

        StoredMedia stored = uploadMediaUseCase.execute(new UploadMediaUseCase.UploadMediaInput(
                userId,
                scope,
                bytes,
                file.getContentType()
        ));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(MediaUploadResponse.from(stored)));
    }

    @DeleteMapping
    @Operation(summary = "Remover imagem órfã do object storage", description = "Permite limpeza compensatória de objeto enviado pelo próprio usuário ou por equipe editorial")
    public ResponseEntity<Void> delete(
            @RequestParam("key") String key,
            @CurrentUserId UUID userId
    ) {
        DeleteMediaUseCase deleteUseCase = deleteMediaUseCaseProvider.getIfAvailable();
        if (deleteUseCase != null) {
            deleteUseCase.execute(userId, key);
        }
        return ResponseEntity.noContent().build();
    }

    private String resolveMessage(String key, String fallback) {
        return messageSource.getMessage(key, null, fallback, LocaleContextHolder.getLocale());
    }
}
