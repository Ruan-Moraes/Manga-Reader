package com.toonlira.application.subscription.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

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

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateSubscriptionPlanUseCase")
class CreateSubscriptionPlanUseCaseTest {

    @Mock
    private SubscriptionPlanRepositoryPort planRepository;

    @Mock
    private CacheInvalidationPort cacheInvalidation;

    @InjectMocks
    private CreateSubscriptionPlanUseCase useCase;

    @Test
    @DisplayName("Cria plano ativo com preços multi-moeda, i18n e invalida cache após commit")
    void createsPlanWithMultiCurrencyPricesAndInvalidatesCache() {
        when(planRepository.save(any(SubscriptionPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        SubscriptionPlan saved = useCase.execute(
                SubscriptionPeriod.MONTHLY,
                1990L,
                Map.of("pt-BR", "Plano Mensal", "en-US", "Monthly Plan"),
                Map.of("pt-BR", List.of("Sem anúncios")),
                Map.of("BRL", 2490L, "USD", 499L)
        );

        assertThat(saved.getPeriod()).isEqualTo(SubscriptionPeriod.MONTHLY);
        assertThat(saved.getPriceInCents()).isEqualTo(2490L);
        assertThat(saved.getPrices()).containsEntry("USD", 499L);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getDescription().values().get("pt-BR")).isEqualTo("Plano Mensal");
        verify(cacheInvalidation).clearAfterCommit(CacheNames.SUBSCRIPTION_PLANS);
    }

    @Test
    @DisplayName("Usa BRL fallback quando mapa de preços está nulo ou vazio")
    void fallsBackToPriceInCentsWhenPricesEmpty() {
        when(planRepository.save(any(SubscriptionPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        SubscriptionPlan saved = useCase.execute(SubscriptionPeriod.ANNUAL, 19900L, null, null, Map.of());

        assertThat(saved.getPriceInCents()).isEqualTo(19900L);
        assertThat(saved.getPrices()).containsEntry("BRL", 19900L);
    }
}
