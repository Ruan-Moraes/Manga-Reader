package com.toonlira.application.user.model.admin;

import java.util.Map;

/**
 * Métricas agregadas para o dashboard admin.
 */
public record DashboardMetrics(
        long totalUsers,
        long totalTitles,
        long totalGroups,
        long totalNews,
        long totalEvents,
        Map<String, Long> usersByRole,
        long bannedUsers
) {
}
