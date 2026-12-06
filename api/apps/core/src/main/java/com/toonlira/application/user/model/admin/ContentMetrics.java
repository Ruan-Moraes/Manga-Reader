package com.toonlira.application.user.model.admin;

import java.util.List;
import java.util.Map;

/**
 * Métricas de conteúdo para o dashboard admin aprimorado.
 */
public record ContentMetrics(
        Map<String, Long> titlesByStatus,
        Map<String, Long> eventsByStatus,
        List<TopTitle> topTitles
) {
    public record TopTitle(
            String id,
            String name,
            String cover,
            String type,
            Double ratingAverage,
            Long ratingCount
    ) {
    }
}
