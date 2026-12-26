package com.toonlira.presentation.admin.dto;

import java.util.List;
import java.util.Map;

import com.toonlira.shared.application.i18n.RequiredLanguages;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request para criação de título (admin). Mapas multilíngues; pt-BR obrigatório no name.
 * <p>
 * {@code authors}, {@code publishers} e {@code stores} populam as junções relacionais
 * canônicas no PostgreSQL sincronizadas via outbox (DT-52).
 */
public record CreateTitleRequest(
        @NotNull(message = "{validation.title.name.required}") @RequiredLanguages Map<String, String> name,
        @NotBlank(message = "{validation.title.type.required}") String type,
        String cover,
        Map<String, String> synopsis,
        List<String> genres,
        String status,
        boolean adult,
        @Valid @Size(max = 20) List<TitleAliasRequest> aliases,
        @Valid List<AuthorAssignmentRequest> authors,
        List<Long> publishers,
        @Valid List<StoreAssignmentRequest> stores
) {
}
