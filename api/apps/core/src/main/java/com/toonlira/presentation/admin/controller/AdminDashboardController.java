package com.toonlira.presentation.admin.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.toonlira.application.user.usecase.admin.GetContentMetricsUseCase;
import com.toonlira.application.user.usecase.admin.GetDashboardMetricsUseCase;
import com.toonlira.application.user.model.admin.ContentMetrics;
import com.toonlira.application.user.model.admin.DashboardMetrics;
import com.toonlira.shared.dto.ApiResponse;

import lombok.RequiredArgsConstructor;

/**
 * Endpoints admin para métricas do dashboard.
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {
    private final GetDashboardMetricsUseCase getDashboardMetricsUseCase;
    private final GetContentMetricsUseCase getContentMetricsUseCase;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<DashboardMetrics>> getMetrics() {
        var metrics = getDashboardMetricsUseCase.execute();

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    @GetMapping("/content-metrics")
    public ResponseEntity<ApiResponse<ContentMetrics>> getContentMetrics() {
        var metrics = getContentMetricsUseCase.execute();

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }
}
