package com.toonlira.presentation.user.controller;

import java.util.UUID;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import com.toonlira.application.user.usecase.ExportUserDataUseCase;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.web.CurrentUserId;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users/me/data-export")
@RequiredArgsConstructor
public class UserDataExportController {
    private final ExportUserDataUseCase exportUserData;
    private final MessageSource messageSource;

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StreamingResponseBody> export(@CurrentUserId UUID userId) {
        if (userId == null) {
            String message = messageSource.getMessage(
                    "export.auth.required", null, "Autenticação obrigatória.", LocaleContextHolder.getLocale());
            throw new BusinessRuleException(message, 401);
        }
        var header = exportUserData.prepareHeader(userId);
        StreamingResponseBody body = outputStream -> exportUserData.writeExportStream(header, outputStream);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=behavior-data-export.json")
                .body(body);
    }
}
