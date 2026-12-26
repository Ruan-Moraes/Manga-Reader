package com.toonlira.application.store.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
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

import com.toonlira.application.store.port.StoreRepositoryPort;
import com.toonlira.domain.store.entity.Store;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeleteStoreUseCase")
class DeleteStoreUseCaseTest {

    @Mock
    private StoreRepositoryPort storeRepository;

    @InjectMocks
    private DeleteStoreUseCase useCase;

    @Test
    @DisplayName("Exclui loja existente pelo id")
    void deletesExistingStore() {
        UUID id = UUID.randomUUID();
        when(storeRepository.findById(id)).thenReturn(Optional.of(Store.builder().id(id).build()));

        useCase.execute(id);

        verify(storeRepository).deleteById(id);
    }

    @Test
    @DisplayName("Lança 404 quando loja não existe")
    void throwsWhenStoreNotFound() {
        UUID missingId = UUID.randomUUID();
        when(storeRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(storeRepository, never()).deleteById(missingId);
    }
}
