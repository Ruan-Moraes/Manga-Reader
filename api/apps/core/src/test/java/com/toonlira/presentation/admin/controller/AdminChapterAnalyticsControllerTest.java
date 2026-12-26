package com.toonlira.presentation.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.manga.port.ChapterAnalyticsQueryPort.SeriesPoint;
import com.toonlira.application.manga.usecase.admin.GetAdminChapterAnalyticsUseCase;
import com.toonlira.application.manga.usecase.admin.GetAdminChapterAnalyticsUseCase.Comparison;
import com.toonlira.application.manga.usecase.admin.GetAdminChapterAnalyticsUseCase.Metrics;

@WebMvcTest(AdminChapterAnalyticsController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("AdminChapterAnalyticsController")
class AdminChapterAnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenPort tokenPort;

    @MockitoBean
    private GetAdminChapterAnalyticsUseCase useCase;

    @Test
    @DisplayName("GET /api/admin/chapter-analytics/{chapterId} — retorna métricas agregadas")
    void deveRetornarMetricas() throws Exception {
        Metrics metrics = new Metrics(
                "ch-1", 420L, 300L, 180.5, 0.85, 91.2, 20L, 4.5, 15L,
                Map.of("mobile", 250L, "desktop", 170L),
                Map.of("web", 420L),
                null, new Comparison(10.0, 2.5),
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-02T00:00:00Z"),
                120L, 400L
        );
        when(useCase.metrics(eq("ch-1"), any())).thenReturn(metrics);

        mockMvc.perform(get("/api/admin/chapter-analytics/ch-1")
                        .param("device", "mobile")
                        .param("platform", "web"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chapterId").value("ch-1"))
                .andExpect(jsonPath("$.data.totalReads").value(420))
                .andExpect(jsonPath("$.data.readsByDevice.mobile").value(250));
    }

    @Test
    @DisplayName("GET /api/admin/chapter-analytics/{chapterId}/series — retorna série temporal")
    void deveRetornarSerieTemporal() throws Exception {
        when(useCase.series(eq("ch-1"), any(), eq("week")))
                .thenReturn(List.of(new SeriesPoint("2026-01-01", 100L), new SeriesPoint("2026-01-08", 150L)));

        mockMvc.perform(get("/api/admin/chapter-analytics/ch-1/series")
                        .param("granularity", "week"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].date").value("2026-01-01"))
                .andExpect(jsonPath("$.data[1].value").value(150));
    }
}
