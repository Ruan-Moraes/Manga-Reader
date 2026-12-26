package com.toonlira.application.store.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.store.port.StoreRepositoryPort;
import com.toonlira.domain.store.entity.Store;
import com.toonlira.domain.store.valueobject.StoreStatus;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateStoreUseCase")
class UpdateStoreUseCaseTest {

    @Mock
    private StoreRepositoryPort storeRepository;

    @InjectMocks
    private UpdateStoreUseCase useCase;

    @Test
    @DisplayName("Atualiza apenas campos não nulos da loja")
    void updatesNonNullFields() {
        UUID id = UUID.randomUUID();
        Store existing = Store.builder()
                .id(id)
                .name(LocalizedString.of(Map.of("pt-BR", "Loja Antiga")))
                .website("https://antiga.com")
                .status(StoreStatus.ACTIVE)
                .displayOrder(1)
                .build();
        when(storeRepository.findById(id)).thenReturn(Optional.of(existing));
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        Store updated = useCase.execute(
                id,
                Map.of("pt-BR", "Loja Nova"),
                null,
                "https://cdn.toonlira.com/logo.png",
                null,
                StoreStatus.INACTIVE,
                5
        );

        assertThat(updated.getName().values().get("pt-BR")).isEqualTo("Loja Nova");
        assertThat(updated.getWebsite()).isEqualTo("https://antiga.com");
        assertThat(updated.getLogo()).isEqualTo("https://cdn.toonlira.com/logo.png");
        assertThat(updated.getStatus()).isEqualTo(StoreStatus.INACTIVE);
        assertThat(updated.getDisplayOrder()).isEqualTo(5);
        verify(storeRepository).save(existing);
    }

    @Test
    @DisplayName("Lança 404 quando loja não existe")
    void throwsWhenStoreNotFound() {
        UUID missingId = UUID.randomUUID();
        when(storeRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(missingId, null, null, null, null, null, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
