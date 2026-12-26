package com.toonlira.application.manga.usecase.admin;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.manga.outbox.TitleRelationalDeleteCommand;
import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.shared.outbox.OutboxCommandPort;
import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.application.user.port.ReadingProgressRepositoryPort;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeleteTitleUseCase")
class DeleteTitleUseCaseTest {

    @Mock
    private TitleRepositoryPort titleRepository;

    @Mock
    private CacheInvalidationPort cacheInvalidation;

    @Mock
    private ReadingProgressRepositoryPort readingProgressRepository;

    @Mock
    private OutboxCommandPort outboxCommands;

    @InjectMocks
    private DeleteTitleUseCase deleteTitleUseCase;

    @Test
    @DisplayName("Deve excluir título existente e enfileirar limpeza relacional no outbox (DT-52)")
    void deveExcluirTituloExistente() {
        Title title = Title.builder().id("title-1").name(LocalizedString.ofDefault("Test")).build();
        when(titleRepository.findById("title-1")).thenReturn(Optional.of(title));

        deleteTitleUseCase.execute("title-1");

        verify(readingProgressRepository).deleteByTitleId("title-1");
        verify(titleRepository).deleteById("title-1");
        verify(outboxCommands).enqueueCrossDb(
                TitleRelationalDeleteCommand.ROUTING_KEY,
                new TitleRelationalDeleteCommand("title-1"));
    }

    @Test
    @DisplayName("Deve lançar exceção quando título não existe")
    void deveLancarExcecaoQuandoNaoExiste() {
        when(titleRepository.findById("invalid")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deleteTitleUseCase.execute("invalid"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Title");
    }
}
