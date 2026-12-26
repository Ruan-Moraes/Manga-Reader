package com.toonlira.application.manga.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.manga.outbox.TitleRelationalSyncCommand;
import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.manga.service.GenreValidator;
import com.toonlira.application.manga.service.TitleAssociationWriter;
import com.toonlira.application.manga.service.TitleStoreAssociationWriter;
import com.toonlira.application.shared.outbox.OutboxCommandPort;
import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateTitleUseCase")
class UpdateTitleUseCaseTest {

    @Mock
    private TitleRepositoryPort titleRepository;

    @Mock
    private CacheInvalidationPort cacheInvalidation;

    @Mock
    private GenreValidator genreValidator;

    @Mock
    private TitleAssociationWriter associationWriter;

    @Mock
    private TitleStoreAssociationWriter storeAssociationWriter;

    @Mock
    private OutboxCommandPort outboxCommands;

    @InjectMocks
    private UpdateTitleUseCase updateTitleUseCase;

    private Title buildTitle() {
        return Title.builder()
                .id("title-1")
                .name(LocalizedString.ofDefault("Original"))
                .type("manga")
                .status("ONGOING")
                .genres(List.of("Action"))
                .build();
    }

    @Test
    @DisplayName("Deve atualizar apenas campos não-null preservando junções quando nulas")
    void deveAtualizarApenasCamposNaoNull() {
        Title title = buildTitle();
        when(titleRepository.findById("title-1")).thenReturn(Optional.of(title));
        when(titleRepository.save(any(Title.class))).thenAnswer(inv -> inv.getArgument(0));

        Title result = updateTitleUseCase.execute(
                "title-1", Map.of("pt-BR", "New Name"), null, null, null, null, null, null
        );

        assertThat(result.getName().resolve(Locale.forLanguageTag("pt-BR"))).isEqualTo("New Name");
        assertThat(result.getType()).isEqualTo("manga");
        assertThat(result.getStatus()).isEqualTo("ONGOING");
        verify(titleRepository).save(title);

        ArgumentCaptor<TitleRelationalSyncCommand> captor = ArgumentCaptor.forClass(TitleRelationalSyncCommand.class);
        verify(outboxCommands).enqueueCrossDb(eq(TitleRelationalSyncCommand.ROUTING_KEY), captor.capture());
        assertThat(captor.getValue().replaceAuthors()).isFalse();
        assertThat(captor.getValue().replacePublishers()).isFalse();
        assertThat(captor.getValue().replaceStores()).isFalse();
    }

    @Test
    @DisplayName("Deve atualizar todos os campos e sincronizar flag adult via outbox")
    void deveAtualizarTodosCampos() {
        Title title = buildTitle();
        when(titleRepository.findById("title-1")).thenReturn(Optional.of(title));
        when(titleRepository.save(any(Title.class))).thenAnswer(inv -> inv.getArgument(0));

        Title result = updateTitleUseCase.execute(
                "title-1", Map.of("pt-BR", "New"), "manhwa", "new-cover.jpg", Map.of("pt-BR", "New synopsis"),
                List.of("Romance"), "COMPLETED", true
        );

        assertThat(result.getName().resolve(Locale.forLanguageTag("pt-BR"))).isEqualTo("New");
        assertThat(result.getType()).isEqualTo("manhwa");
        assertThat(result.isAdult()).isTrue();
        assertThat(result.getGenres()).containsExactly("Romance");

        ArgumentCaptor<TitleRelationalSyncCommand> captor = ArgumentCaptor.forClass(TitleRelationalSyncCommand.class);
        verify(outboxCommands).enqueueCrossDb(eq(TitleRelationalSyncCommand.ROUTING_KEY), captor.capture());
        assertThat(captor.getValue().adult()).isTrue();
    }

    @Test
    @DisplayName("Deve lançar exceção quando título não existe")
    void deveLancarExcecaoQuandoNaoExiste() {
        when(titleRepository.findById("invalid")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> updateTitleUseCase.execute(
                "invalid", Map.of("pt-BR", "Name"), null, null, null, null, null, null
        ))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Title");
    }
}
