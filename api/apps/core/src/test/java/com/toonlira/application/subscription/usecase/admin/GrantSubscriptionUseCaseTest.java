package com.toonlira.application.subscription.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.subscription.port.SubscriptionAuditPort;
import com.toonlira.application.subscription.port.SubscriptionPlanRepositoryPort;
import com.toonlira.application.subscription.port.SubscriptionRepositoryPort;
import com.toonlira.domain.subscription.entity.Subscription;
import com.toonlira.domain.subscription.entity.SubscriptionPlan;
import com.toonlira.domain.subscription.valueobject.SubscriptionPeriod;
import com.toonlira.domain.subscription.valueobject.SubscriptionStatus;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("GrantSubscriptionUseCase")
class GrantSubscriptionUseCaseTest {

    @Mock
    private SubscriptionRepositoryPort subscriptionRepository;

    @Mock
    private SubscriptionPlanRepositoryPort planRepository;

    @Mock
    private SubscriptionAuditPort auditPort;

    @InjectMocks
    private GrantSubscriptionUseCase useCase;

    @Test
    @DisplayName("Concede assinatura ativa com período do plano e registra log de auditoria")
    void grantsActiveSubscriptionAndLogsAudit() {
        UUID userId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();
        SubscriptionPlan plan = SubscriptionPlan.builder()
                .id(planId)
                .period(SubscriptionPeriod.MONTHLY)
                .priceInCents(1990L)
                .build();
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(inv -> {
            Subscription s = inv.getArgument(0);
            s.setId(subId);
            return s;
        });

        Subscription saved = useCase.execute(userId, planId);

        assertThat(saved.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(saved.getExternalPaymentId()).isEqualTo("ADMIN_GRANT");
        assertThat(saved.getEndDate()).isAfter(saved.getStartDate());
        verify(auditPort).log(eq(subId), eq(userId), eq("GRANTED"), isNull(), any(String.class));
    }

    @Test
    @DisplayName("Lança 404 quando plano não existe")
    void throwsWhenPlanNotFound() {
        UUID userId = UUID.randomUUID();
        UUID missingPlanId = UUID.randomUUID();
        when(planRepository.findById(missingPlanId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(userId, missingPlanId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
