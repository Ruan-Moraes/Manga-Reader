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
import com.toonlira.application.subscription.port.SubscriptionRepositoryPort;
import com.toonlira.domain.subscription.entity.Subscription;
import com.toonlira.domain.subscription.valueobject.SubscriptionStatus;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("RevokeSubscriptionUseCase")
class RevokeSubscriptionUseCaseTest {

    @Mock
    private SubscriptionRepositoryPort subscriptionRepository;

    @Mock
    private SubscriptionAuditPort auditPort;

    @InjectMocks
    private RevokeSubscriptionUseCase useCase;

    @Test
    @DisplayName("Cancela assinatura existente e registra auditoria REVOKED")
    void revokesSubscriptionAndLogsAudit() {
        UUID subId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Subscription existing = Subscription.builder()
                .id(subId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findById(subId)).thenReturn(Optional.of(existing));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(inv -> inv.getArgument(0));

        Subscription saved = useCase.execute(subId);

        assertThat(saved.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        verify(auditPort).log(eq(subId), eq(userId), eq("REVOKED"), isNull(), any(String.class));
    }

    @Test
    @DisplayName("Lança 404 quando assinatura não existe")
    void throwsWhenSubscriptionNotFound() {
        UUID missingId = UUID.randomUUID();
        when(subscriptionRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
