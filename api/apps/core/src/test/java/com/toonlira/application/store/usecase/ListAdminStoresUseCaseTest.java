package com.toonlira.application.store.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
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

import com.toonlira.application.store.port.StoreRepositoryPort;
import com.toonlira.domain.store.entity.Store;
import com.toonlira.domain.store.valueobject.StoreStatus;
import com.toonlira.shared.domain.i18n.LocalizedString;

@ExtendWith(MockitoExtension.class)
@DisplayName("ListAdminStoresUseCase")
class ListAdminStoresUseCaseTest {

    @Mock
    private StoreRepositoryPort storeRepository;

    @InjectMocks
    private ListAdminStoresUseCase useCase;

    @Test
    @DisplayName("Normaliza busca com espaços e delega filtros de status e paginação")
    void trimsSearchAndDelegatesFilters() {
        Pageable pageable = PageRequest.of(0, 10);
        Store store = Store.builder()
                .id(UUID.randomUUID())
                .name(LocalizedString.of(Map.of("pt-BR", "Amazon")))
                .status(StoreStatus.ACTIVE)
                .build();
        when(storeRepository.search("Amazon", StoreStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(store), pageable, 1));

        Page<Store> result = useCase.execute("  Amazon  ", StoreStatus.ACTIVE, pageable);

        assertThat(result.getContent()).containsExactly(store);
        verify(storeRepository).search("Amazon", StoreStatus.ACTIVE, pageable);
    }

    @Test
    @DisplayName("Converte busca em branco para null")
    void convertsBlankSearchToNull() {
        Pageable pageable = PageRequest.of(0, 20);
        when(storeRepository.search(null, null, pageable)).thenReturn(Page.empty(pageable));

        Page<Store> result = useCase.execute("   ", null, pageable);

        assertThat(result).isEmpty();
        verify(storeRepository).search(null, null, pageable);
    }
}
