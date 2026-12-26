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

import com.toonlira.application.subscription.port.SubscriptionPlanRepositoryPort;
import com.toonlira.domain.subscription.entity.SubscriptionPlan;
import com.toonlira.domain.subscription.valueobject.SubscriptionPeriod;

@ExtendWith(MockitoExtension.class)
@DisplayName("ListSubscriptionPlansAdminUseCase")
class ListSubscriptionPlansAdminUseCaseTest {

    @Mock
    private SubscriptionPlanRepositoryPort planRepository;

    @InjectMocks
    private ListSubscriptionPlansAdminUseCase useCase;

    @Test
    @DisplayName("Lista todos os planos paginados incluindo inativos")
    void listsAllPlansPaginated() {
        Pageable pageable = PageRequest.of(0, 10);
        SubscriptionPlan active = SubscriptionPlan.builder().id(UUID.randomUUID()).period(SubscriptionPeriod.MONTHLY).active(true).build();
        SubscriptionPlan inactive = SubscriptionPlan.builder().id(UUID.randomUUID()).period(SubscriptionPeriod.ANNUAL).active(false).build();
        when(planRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(active, inactive), pageable, 2));

        Page<SubscriptionPlan> page = useCase.execute(pageable);

        assertThat(page.getContent()).containsExactly(active, inactive);
        verify(planRepository).findAll(pageable);
    }
}
