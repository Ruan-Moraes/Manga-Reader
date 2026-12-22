package com.toonlira.application.manga.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Map;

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
import com.toonlira.domain.author.valueobject.AuthorRole;
import com.toonlira.domain.manga.entity.Title;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateTitleUseCase")
class CreateTitleUseCaseTest {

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
    private CreateTitleUseCase createTitleUseCase;

    @Test
    @DisplayName("Deve criar título e enfileirar sincronização relacional canônica no outbox (DT-52)")
    void deveCriarTituloEEnfileirarSyncNoOutbox() {
        when(titleRepository.save(any(Title.class))).thenAnswer(inv -> {
            Title t = inv.getArgument(0);
            t.setId("generated-id");
            return t;
        });

        var authors = List.of(new TitleAuthorAssignment(10L, AuthorRole.AUTHOR));
        var publishers = List.of(20L);
        Title result = createTitleUseCase.execute(
                Map.of("pt-BR", "Naruto"), "manga", "cover.jpg", Map.of("pt-BR", "Synopsis here"),
                List.of("Action", "Adventure"), "ONGOING", false,
                null, authors, publishers, null
        );

        assertThat(result.getName().resolve(Locale.forLanguageTag("pt-BR"))).isEqualTo("Naruto");
        assertThat(result.getType()).isEqualTo("manga");
        assertThat(result.getGenres()).containsExactly("Action", "Adventure");
        assertThat(result.isAdult()).isFalse();
        verify(associationWriter).validateReferences(authors, publishers);
        verify(titleRepository).save(any(Title.class));

        ArgumentCaptor<TitleRelationalSyncCommand> cmdCaptor = ArgumentCaptor.forClass(TitleRelationalSyncCommand.class);
        verify(outboxCommands).enqueueCrossDb(eq(TitleRelationalSyncCommand.ROUTING_KEY), cmdCaptor.capture());
        assertThat(cmdCaptor.getValue().titleId()).isEqualTo("generated-id");
        assertThat(cmdCaptor.getValue().replaceAuthors()).isTrue();
        assertThat(cmdCaptor.getValue().authors()).containsExactlyElementsOf(authors);
        assertThat(cmdCaptor.getValue().replacePublishers()).isTrue();
        assertThat(cmdCaptor.getValue().publisherIds()).containsExactly(20L);
    }

    @Test
    @DisplayName("Deve criar título com genres null tratados como lista vazia")
    void deveCriarTituloComGenresNull() {
        when(titleRepository.save(any(Title.class))).thenAnswer(inv -> inv.getArgument(0));

        Title result = createTitleUseCase.execute(
                Map.of("pt-BR", "Test"), "manhwa", null, null, null, null, false
        );

        assertThat(result.getGenres()).isEmpty();
    }
}
