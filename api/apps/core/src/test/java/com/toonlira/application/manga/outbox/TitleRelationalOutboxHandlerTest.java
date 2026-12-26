package com.toonlira.application.manga.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.toonlira.application.manga.port.TitleVisibilityFlagPort;
import com.toonlira.application.manga.service.TitleAssociationWriter;
import com.toonlira.application.manga.service.TitleReferenceCleaner;
import com.toonlira.application.manga.service.TitleStoreAssociationWriter;
import com.toonlira.application.manga.usecase.admin.TitleAuthorAssignment;
import com.toonlira.application.manga.usecase.admin.TitleStoreAssignment;
import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;
import com.toonlira.domain.author.entity.Author;
import com.toonlira.domain.author.entity.TitleAuthor;
import com.toonlira.domain.author.valueobject.AuthorRole;
import com.toonlira.domain.publisher.entity.Publisher;
import com.toonlira.domain.publisher.entity.TitlePublisher;
import com.toonlira.presentation.manga.mapper.TitleAssociationMapper;

@ExtendWith(MockitoExtension.class)
@DisplayName("TitleRelationalOutboxHandler & Canonical Mapper (DT-52)")
class TitleRelationalOutboxHandlerTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private TitleAssociationWriter associationWriter;

    @Mock
    private TitleStoreAssociationWriter storeAssociationWriter;

    @Mock
    private TitleReferenceCleaner referenceCleaner;

    @Mock
    private TitleVisibilityFlagPort visibilityFlagPort;

    private TitleRelationalOutboxHandler handler;

    @BeforeEach
    void setUp() {
        handler = new TitleRelationalOutboxHandler(
                associationWriter, storeAssociationWriter, referenceCleaner, visibilityFlagPort, objectMapper);
    }

    @Test
    @DisplayName("Deve sincronizar visibilidade, autores, editoras e lojas no PostgreSQL a partir do comando outbox")
    void appliesSyncCommandToPostgresPorts() throws Exception {
        UUID storeId = UUID.randomUUID();
        var authors = List.of(new TitleAuthorAssignment(1L, AuthorRole.AUTHOR));
        var publishers = List.of(7L);
        var stores = List.of(new TitleStoreAssignment(storeId, "https://store.example/title-1"));
        var cmd = new TitleRelationalSyncCommand(
                "title-1", true, true, authors, true, publishers, true, stores);

        OutboxEnvelope env = new OutboxEnvelope(
                UUID.randomUUID(),
                OutboxDestination.CROSS_DB,
                TitleRelationalSyncCommand.ROUTING_KEY,
                TitleRelationalSyncCommand.class.getName(),
                objectMapper.writeValueAsString(cmd),
                0,
                Instant.now());

        handler.handle(env);

        verify(visibilityFlagPort).upsert("title-1", true);
        verify(associationWriter).replace("title-1", authors, publishers);
        verify(storeAssociationWriter).replace("title-1", stores);
    }

    @Test
    @DisplayName("PATCH parcial com replace=false preserva junções existentes e atualiza apenas visibilidade")
    void preservesExistingAssociationsWhenReplaceFlagsAreFalse() throws Exception {
        var cmd = new TitleRelationalSyncCommand(
                "title-1", false, false, null, false, null, false, null);

        OutboxEnvelope env = new OutboxEnvelope(
                UUID.randomUUID(),
                OutboxDestination.CROSS_DB,
                TitleRelationalSyncCommand.ROUTING_KEY,
                TitleRelationalSyncCommand.class.getName(),
                objectMapper.writeValueAsString(cmd),
                0,
                Instant.now());

        handler.handle(env);

        verify(visibilityFlagPort).upsert("title-1", false);
        verifyNoInteractions(associationWriter, storeAssociationWriter);
    }

    @Test
    @DisplayName("Deve limpar todas as referências relacionais ao processar comando de exclusão")
    void appliesDeleteCommandToPostgresPorts() throws Exception {
        var cmd = new TitleRelationalDeleteCommand("title-99");
        OutboxEnvelope env = new OutboxEnvelope(
                UUID.randomUUID(),
                OutboxDestination.CROSS_DB,
                TitleRelationalDeleteCommand.ROUTING_KEY,
                TitleRelationalDeleteCommand.class.getName(),
                objectMapper.writeValueAsString(cmd),
                0,
                Instant.now());

        handler.handle(env);

        verify(associationWriter).clear("title-99");
        verify(referenceCleaner).clear("title-99");
        verify(visibilityFlagPort).deleteByTitleId("title-99");
    }

    @Test
    @DisplayName("TitleAssociationMapper deriva author, artist e publisher canonicamente das junções")
    void derivesDisplayStringsFromCanonicalJunctions() {
        Author writer = Author.builder().id(1L).name("Chugong").slug("chugong").build();
        Author artist = Author.builder().id(2L).name("DUBU").slug("dubu").build();
        Publisher pub = Publisher.builder().id(3L).name("D&C Media").slug("dc-media").build();

        List<TitleAuthor> authorLinks = List.of(
                TitleAuthor.builder().titleId("t1").author(writer).role(AuthorRole.AUTHOR).build(),
                TitleAuthor.builder().titleId("t1").author(artist).role(AuthorRole.ARTIST).build()
        );
        List<TitlePublisher> pubLinks = List.of(
                TitlePublisher.builder().titleId("t1").publisher(pub).build()
        );

        assertThat(TitleAssociationMapper.formatAuthorsByRole(authorLinks, AuthorRole.AUTHOR)).isEqualTo("Chugong");
        assertThat(TitleAssociationMapper.formatAuthorsByRole(authorLinks, AuthorRole.ARTIST)).isEqualTo("DUBU");
        assertThat(TitleAssociationMapper.formatPublishers(pubLinks)).isEqualTo("D&C Media");
        assertThat(TitleAssociationMapper.formatAuthorsByRole(List.of(), AuthorRole.AUTHOR)).isNull();
    }
}
