package com.toonlira.presentation.media.controller;

import java.io.IOException;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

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
 * Endpoint autenticado de upload de imagens para object storage (DT-44).
 */
@RestController
@RequestMapping("/api/media")
@RequiredArgsConstructor
@Tag(name = "Media", description = "Upload e armazenamento de imagens (S3 / R2 / MinIO)")
public class MediaController {
    private final UploadMediaUseCase uploadMediaUseCase;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Enviar imagem para object storage", description = "Valida tamanho, MIME e magic bytes por escopo e armazena no S3/MinIO")
    public ResponseEntity<ApiResponse<MediaUploadResponse>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("scope") String scope,
            @CurrentUserId UUID userId
    ) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException(
                    "O arquivo enviado está vazio.",
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BusinessRuleException(
                    "Não foi possível ler o arquivo enviado.",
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
}
