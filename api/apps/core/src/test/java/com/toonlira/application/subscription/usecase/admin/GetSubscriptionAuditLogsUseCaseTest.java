package com.toonlira.application.subscription.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.toonlira.application.subscription.port.SubscriptionAuditLogRepositoryPort;
import com.toonlira.domain.subscription.entity.SubscriptionAuditLog;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetSubscriptionAuditLogsUseCase")
class GetSubscriptionAuditLogsUseCaseTest {

    @Mock
    private SubscriptionAuditLogRepositoryPort auditLogRepository;

    @InjectMocks
    private GetSubscriptionAuditLogsUseCase useCase;

    @Test
    @DisplayName("Consulta logs de auditoria por assinatura e por usuário")
    void queriesAuditLogsBySubscriptionAndByUser() {
        UUID subId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 20);
        SubscriptionAuditLog entry = SubscriptionAuditLog.builder()
                .id(UUID.randomUUID())
                .subscriptionId(subId)
                .userId(userId)
                .action("GRANTED")
                .build();

        when(auditLogRepository.findBySubscriptionId(subId, pageable))
                .thenReturn(new PageImpl<>(List.of(entry), pageable, 1));
        when(auditLogRepository.findByUserId(userId, pageable))
                .thenReturn(new PageImpl<>(List.of(entry), pageable, 1));

        Page<SubscriptionAuditLog> bySub = useCase.executeBySubscription(subId, pageable);
        Page<SubscriptionAuditLog> byUser = useCase.executeByUser(userId, pageable);

        assertThat(bySub.getContent()).containsExactly(entry);
        assertThat(byUser.getContent()).containsExactly(entry);
        verify(auditLogRepository).findBySubscriptionId(subId, pageable);
        verify(auditLogRepository).findByUserId(userId, pageable);
    }
}
