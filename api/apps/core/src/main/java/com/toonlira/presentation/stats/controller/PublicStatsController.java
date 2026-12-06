package com.toonlira.presentation.stats.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.toonlira.application.stats.usecase.GetPublicStatsUseCase;
import com.toonlira.application.stats.model.PublicStats;
import com.toonlira.shared.dto.ApiResponse;

import lombok.RequiredArgsConstructor;

/**
 * Endpoints públicos de estatísticas da plataforma.
 * Não requer autenticação — usados pela landing page.
 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicStatsController {

    private final GetPublicStatsUseCase getPublicStatsUseCase;

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<PublicStats>> getStats() {
        PublicStats stats = getPublicStatsUseCase.execute();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }
}
