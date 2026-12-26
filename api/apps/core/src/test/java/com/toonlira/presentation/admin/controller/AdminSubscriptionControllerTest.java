package com.toonlira.presentation.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.subscription.usecase.admin.CreateSubscriptionPlanUseCase;
import com.toonlira.application.subscription.usecase.admin.GetSubscriptionAuditLogsUseCase;
import com.toonlira.application.subscription.usecase.admin.GetSubscriptionGrowthUseCase;
import com.toonlira.application.subscription.usecase.admin.GetSubscriptionGrowthUseCase.MonthlyGrowthEntry;
import com.toonlira.application.subscription.usecase.admin.GetSubscriptionGrowthUseCase.SubscriptionGrowth;
import com.toonlira.application.subscription.usecase.admin.GetSubscriptionSummaryUseCase;
import com.toonlira.application.subscription.usecase.admin.GrantSubscriptionUseCase;
import com.toonlira.application.subscription.usecase.admin.ListSubscriptionPlansAdminUseCase;
import com.toonlira.application.subscription.usecase.admin.ListSubscriptionsAdminUseCase;
import com.toonlira.application.subscription.usecase.admin.RevokeSubscriptionUseCase;
import com.toonlira.application.subscription.usecase.admin.UpdateSubscriptionPlanUseCase;
import com.toonlira.application.subscription.usecase.admin.UpdateSubscriptionStatusAdminUseCase;
import com.toonlira.domain.subscription.entity.Subscription;
import com.toonlira.domain.subscription.entity.SubscriptionAuditLog;
import com.toonlira.domain.subscription.entity.SubscriptionPlan;
import com.toonlira.domain.subscription.valueobject.SubscriptionPeriod;
import com.toonlira.domain.subscription.valueobject.SubscriptionStatus;

@WebMvcTest(AdminSubscriptionController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("AdminSubscriptionController")
class AdminSubscriptionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenPort tokenPort;

    @MockitoBean
    private ListSubscriptionsAdminUseCase listSubscriptionsUseCase;

    @MockitoBean
    private UpdateSubscriptionStatusAdminUseCase updateStatusUseCase;

    @MockitoBean
    private GetSubscriptionSummaryUseCase summaryUseCase;

    @MockitoBean
    private ListSubscriptionPlansAdminUseCase listPlansUseCase;

    @MockitoBean
    private CreateSubscriptionPlanUseCase createPlanUseCase;

    @MockitoBean
    private UpdateSubscriptionPlanUseCase updatePlanUseCase;

    @MockitoBean
    private GrantSubscriptionUseCase grantUseCase;

    @MockitoBean
    private RevokeSubscriptionUseCase revokeUseCase;

    @MockitoBean
    private GetSubscriptionAuditLogsUseCase auditLogsUseCase;

    @MockitoBean
    private GetSubscriptionGrowthUseCase growthUseCase;

    private static final UUID SUBSCRIPTION_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static SubscriptionPlan buildPlan() {
        return SubscriptionPlan.builder()
                .id(UUID.randomUUID())
                .period(SubscriptionPeriod.MONTHLY)
                .priceInCents(1990L)
                .description(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Mensal"))
                .features(com.toonlira.shared.domain.i18n.LocalizedStringList.ofDefault(List.of("HD", "Offline")))
                .build();
    }

    private static Subscription buildSubscription() {
        return Subscription.builder()
                .id(SUBSCRIPTION_ID)
                .userId(USER_ID)
                .plan(buildPlan())
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusMonths(1))
                .status(SubscriptionStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Nested
    @DisplayName("GET /api/admin/subscriptions")
    class ListSubscriptions {

        @Test
        @DisplayName("deve retornar 200 com lista paginada")
        void deveRetornar200ComListaPaginada() throws Exception {
            var page = new PageImpl<>(List.of(buildSubscription()));
            when(listSubscriptionsUseCase.execute(any(), any(Pageable.class))).thenReturn(page);

            mockMvc.perform(get("/api/admin/subscriptions"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"))
                    .andExpect(jsonPath("$.data.content[0].planPeriod").value("MONTHLY"));
        }

        @Test
        @DisplayName("deve filtrar por status quando parametro fornecido")
        void deveFiltrarPorStatus() throws Exception {
            var subscription = buildSubscription();
            subscription.setStatus(SubscriptionStatus.EXPIRED);
            var page = new PageImpl<>(List.of(subscription));
            when(listSubscriptionsUseCase.execute(eq(SubscriptionStatus.EXPIRED), any(Pageable.class)))
                    .thenReturn(page);

            mockMvc.perform(get("/api/admin/subscriptions?status=expired"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].status").value("EXPIRED"));
        }
    }

    @Nested
    @DisplayName("GET /api/admin/subscriptions/summary")
    class GetSummary {

        @Test
        @DisplayName("deve retornar 200 com contagens por status")
        void deveRetornar200ComSumario() throws Exception {
            Map<SubscriptionStatus, Long> counts = new EnumMap<>(SubscriptionStatus.class);
            counts.put(SubscriptionStatus.ACTIVE, 5L);
            counts.put(SubscriptionStatus.EXPIRED, 2L);
            counts.put(SubscriptionStatus.CANCELLED, 1L);
            when(summaryUseCase.execute()).thenReturn(counts);

            mockMvc.perform(get("/api/admin/subscriptions/summary"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.totalActive").value(5))
                    .andExpect(jsonPath("$.data.totalExpired").value(2))
                    .andExpect(jsonPath("$.data.totalCancelled").value(1));
        }
    }

    @Nested
    @DisplayName("PATCH /api/admin/subscriptions/{id}/status")
    class UpdateStatus {

        @Test
        @DisplayName("deve retornar 200 com assinatura atualizada")
        void deveRetornar200AoAtualizarStatus() throws Exception {
            var updated = buildSubscription();
            updated.setStatus(SubscriptionStatus.CANCELLED);
            when(updateStatusUseCase.execute(eq(SUBSCRIPTION_ID), eq(SubscriptionStatus.CANCELLED)))
                    .thenReturn(updated);

            mockMvc.perform(patch("/api/admin/subscriptions/" + SUBSCRIPTION_ID + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"CANCELLED\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        }

        @Test
        @DisplayName("deve retornar 400 quando status ausente")
        void deveRetornar400QuandoStatusAusente() throws Exception {
            mockMvc.perform(patch("/api/admin/subscriptions/" + SUBSCRIPTION_ID + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("VALIDATION_FIELD_ERROR"))
                    .andExpect(jsonPath("$.statusCode").value(400))
                    .andExpect(jsonPath("$.fieldErrors.status").exists());
        }
    }

    @Nested
    @DisplayName("Grant, Revoke, Plans, Audit Logs e Growth Series")
    class ExtendedAdminEndpoints {

        @Test
        @DisplayName("POST /api/admin/subscriptions/grant — deve conceder assinatura e retornar 201")
        void deveConcederAssinatura() throws Exception {
            UUID planId = UUID.randomUUID();
            when(grantUseCase.execute(USER_ID, planId)).thenReturn(buildSubscription());

            mockMvc.perform(post("/api/admin/subscriptions/grant")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"userId\":\"" + USER_ID + "\",\"planId\":\"" + planId + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        }

        @Test
        @DisplayName("POST /api/admin/subscriptions/{id}/revoke — deve revogar assinatura e retornar 200")
        void deveRevogarAssinatura() throws Exception {
            var revoked = buildSubscription();
            revoked.setStatus(SubscriptionStatus.CANCELLED);
            when(revokeUseCase.execute(SUBSCRIPTION_ID)).thenReturn(revoked);

            mockMvc.perform(post("/api/admin/subscriptions/" + SUBSCRIPTION_ID + "/revoke"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        }

        @Test
        @DisplayName("GET /api/admin/subscriptions/plans — deve listar planos paginados")
        void deveListarPlanos() throws Exception {
            when(listPlansUseCase.execute(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(buildPlan())));

            mockMvc.perform(get("/api/admin/subscriptions/plans"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].period").value("MONTHLY"));
        }

        @Test
        @DisplayName("POST /api/admin/subscriptions/plans — deve criar plano e retornar 201")
        void deveCriarPlano() throws Exception {
            when(createPlanUseCase.execute(eq(SubscriptionPeriod.MONTHLY), eq(1990L), any(), any(), any()))
                    .thenReturn(buildPlan());

            mockMvc.perform(post("/api/admin/subscriptions/plans")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "period": "MONTHLY",
                                      "priceInCents": 1990,
                                      "description": {"pt-BR": "Mensal"},
                                      "features": {"pt-BR": ["HD", "Offline"]}
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.priceInCents").value(1990));
        }

        @Test
        @DisplayName("PATCH /api/admin/subscriptions/plans/{id} — deve atualizar plano e retornar 200")
        void deveAtualizarPlano() throws Exception {
            UUID planId = UUID.randomUUID();
            when(updatePlanUseCase.execute(eq(planId), any(), any(), any(), any(), any()))
                    .thenReturn(buildPlan());

            mockMvc.perform(patch("/api/admin/subscriptions/plans/" + planId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"priceInCents\": 2490, \"active\": true}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.period").value("MONTHLY"));
        }

        @Test
        @DisplayName("GET /api/admin/subscriptions/{id}/logs — deve retornar logs de auditoria")
        void deveListarLogsAuditoria() throws Exception {
            SubscriptionAuditLog log = SubscriptionAuditLog.builder()
                    .id(UUID.randomUUID())
                    .subscriptionId(SUBSCRIPTION_ID)
                    .userId(USER_ID)
                    .action("GRANTED")
                    .details("Admin grant")
                    .createdAt(LocalDateTime.now())
                    .build();
            when(auditLogsUseCase.executeBySubscription(eq(SUBSCRIPTION_ID), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(log)));

            mockMvc.perform(get("/api/admin/subscriptions/" + SUBSCRIPTION_ID + "/logs"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].action").value("GRANTED"));
        }

        @Test
        @DisplayName("GET /api/admin/subscriptions/growth-series — deve retornar série de crescimento")
        void deveRetornarSerieCrescimento() throws Exception {
            var growth = new SubscriptionGrowth(
                    List.of(new MonthlyGrowthEntry("2026-12", 15L, 3L, 12L)),
                    15L,
                    3L
            );
            when(growthUseCase.execute(24)).thenReturn(growth);

            mockMvc.perform(get("/api/admin/subscriptions/growth-series").param("months", "30"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.totalNew").value(15))
                    .andExpect(jsonPath("$.data.totalCancelled").value(3))
                    .andExpect(jsonPath("$.data.entries[0].netGrowth").value(12));
        }
    }
}
