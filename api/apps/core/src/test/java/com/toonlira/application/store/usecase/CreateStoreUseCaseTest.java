package com.toonlira.application.store.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.store.port.StoreRepositoryPort;
import com.toonlira.domain.store.entity.Store;
import com.toonlira.domain.store.valueobject.StoreStatus;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateStoreUseCase")
class CreateStoreUseCaseTest {

    @Mock
    private StoreRepositoryPort storeRepository;

    @InjectMocks
    private CreateStoreUseCase useCase;

    @Test
    @DisplayName("Cria loja com nome localizado, status e ordem de exibição")
    void createsStore() {
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        Store created = useCase.execute(
                Map.of("pt-BR", "Panini Store", "en-US", "Panini Store"),
                "https://panini.com.br",
                "https://cdn.toonlira.com/panini-logo.webp",
                "https://cdn.toonlira.com/panini-icon.webp",
                StoreStatus.ACTIVE,
                2
        );

        assertThat(created.getName().values().get("pt-BR")).isEqualTo("Panini Store");
        assertThat(created.getWebsite()).isEqualTo("https://panini.com.br");
        assertThat(created.getLogo()).isEqualTo("https://cdn.toonlira.com/panini-logo.webp");
        assertThat(created.getIcon()).isEqualTo("https://cdn.toonlira.com/panini-icon.webp");
        assertThat(created.getStatus()).isEqualTo(StoreStatus.ACTIVE);
        assertThat(created.getDisplayOrder()).isEqualTo(2);
        verify(storeRepository).save(any(Store.class));
    }
}
