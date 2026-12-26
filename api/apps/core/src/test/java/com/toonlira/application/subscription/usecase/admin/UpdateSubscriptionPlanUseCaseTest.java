package com.toonlira.application.subscription.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.application.subscription.port.SubscriptionPlanRepositoryPort;
import com.toonlira.domain.subscription.entity.SubscriptionPlan;
import com.toonlira.domain.subscription.valueobject.SubscriptionPeriod;
import com.toonlira.shared.constant.CacheNames;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateSubscriptionPlanUseCase")
class UpdateSubscriptionPlanUseCaseTest {

    @Mock
    private SubscriptionPlanRepositoryPort planRepository;

    @Mock
    private CacheInvalidationPort cacheInvalidation;

    @InjectMocks
    private UpdateSubscriptionPlanUseCase useCase;

    @Test
    @DisplayName("Atualiza campos fornecidos, sincroniza BRL de prices e invalida cache")
    void updatesPlanFieldsAndInvalidatesCache() {
        UUID planId = UUID.randomUUID();
        SubscriptionPlan existing = SubscriptionPlan.builder()
                .id(planId)
                .period(SubscriptionPeriod.MONTHLY)
                .priceInCents(1990L)
                .active(true)
                .build();
        when(planRepository.findById(planId)).thenReturn(Optional.of(existing));
        when(planRepository.save(any(SubscriptionPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        SubscriptionPlan updated = useCase.execute(
                planId,
                1500L,
                Map.of("pt-BR", "Plano Atualizado"),
                Map.of("pt-BR", List.of("Benefício A")),
                false,
                Map.of("BRL", 2990L, "USD", 599L)
        );

        assertThat(updated.getPriceInCents()).isEqualTo(2990L);
        assertThat(updated.isActive()).isFalse();
        assertThat(updated.getDescription().values().get("pt-BR")).isEqualTo("Plano Atualizado");
        assertThat(updated.getPrices()).containsEntry("USD", 599L);
        verify(cacheInvalidation).clearAfterCommit(CacheNames.SUBSCRIPTION_PLANS);
    }

    @Test
    @DisplayName("Lança 404 quando plano não existe")
    void throwsWhenPlanNotFound() {
        UUID missingId = UUID.randomUUID();
        when(planRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(missingId, 1000L, null, null, null, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
