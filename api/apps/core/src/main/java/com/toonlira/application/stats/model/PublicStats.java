package com.toonlira.application.stats.model;

/**
 * Resposta pública com métricas gerais da plataforma.
 */
public record PublicStats(
        long totalTitles,
        long totalChapters
) {}
