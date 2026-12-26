package com.toonlira.presentation.admin.dto;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * Request admin para atualização de título. Campos nulos ignorados (PATCH).
 * <p>
 * {@code authors}, {@code publishers} e {@code stores} nulos preservam as junções
 * canônicas atuais; não-nulos as substituem (replace) via outbox (DT-52).
 */
public record UpdateTitleRequest(
        Map<String, String> name,
        String type,
        String cover,
        Map<String, String> synopsis,
        List<String> genres,
        String status,
        Boolean adult,
        @Valid @Size(max = 20) List<TitleAliasRequest> aliases,
        @Valid List<AuthorAssignmentRequest> authors,
        List<Long> publishers,
        @Valid List<StoreAssignmentRequest> stores
) {
}
