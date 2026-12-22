package com.toonlira.application.manga.usecase.admin;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.manga.outbox.TitleRelationalSyncCommand;
import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.manga.service.GenreValidator;
import com.toonlira.application.manga.service.TitleAssociationWriter;
import com.toonlira.application.manga.service.TitleStoreAssociationWriter;
import com.toonlira.application.shared.outbox.OutboxCommandPort;
import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.domain.manga.valueobject.TitleAlias;
import com.toonlira.shared.constant.CacheNames;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Atualiza um título existente (admin) e sincroniza suas junções relacionais
 * canônicas e flag de visibilidade via outbox transacional do MongoDB (DT-52, DT-72).
 */
@Service
@Transactional("mongoTransactionManager")
@RequiredArgsConstructor
public class UpdateTitleUseCase {
    private final TitleRepositoryPort titleRepository;
    private final GenreValidator genreValidator;
    private final TitleAssociationWriter associationWriter;
    private final TitleStoreAssociationWriter storeAssociationWriter;
    private final OutboxCommandPort outboxCommands;
    private final CacheInvalidationPort cacheInvalidation;

    public Title execute(String titleId, Map<String, String> name, String type, String cover,
                         Map<String, String> synopsis, List<String> genres,
                         String status, Boolean adult) {
        return execute(titleId, name, type, cover, synopsis, genres, status, adult, null, null, null, null);
    }

    public Title execute(String titleId, Map<String, String> name, String type, String cover,
                         Map<String, String> synopsis, List<String> genres,
                         String status, Boolean adult,
                         List<TitleAlias> aliases,
                         List<TitleAuthorAssignment> authors,
                         List<Long> publisherIds,
                         List<TitleStoreAssignment> stores) {
        Title title = titleRepository.findById(titleId)
                .orElseThrow(() -> new ResourceNotFoundException("Title", "id", titleId));
        if (genres != null) genreValidator.validate(genres);
        if (aliases != null) CreateTitleUseCase.validateAliases(aliases);
        associationWriter.validateReferences(authors, publisherIds);
        storeAssociationWriter.validateReferences(stores);

        apply(title, name, type, cover, synopsis, genres, status, adult, aliases);
        Title saved = titleRepository.save(title);

        outboxCommands.enqueueCrossDb(
                TitleRelationalSyncCommand.ROUTING_KEY,
                new TitleRelationalSyncCommand(
                        titleId,
                        saved.isAdult(),
                        authors != null,
                        authors,
                        publisherIds != null,
                        publisherIds,
                        stores != null,
                        stores));

        cacheInvalidation.evictAfterCommit(CacheNames.TITLE, titleId);
        return saved;
    }

    private static void apply(Title title, Map<String, String> name, String type, String cover,
                              Map<String, String> synopsis, List<String> genres,
                              String status, Boolean adult, List<TitleAlias> aliases) {
        if (name != null) title.setName(LocalizedString.of(name));
        if (aliases != null) title.setAliases(aliases);
        if (type != null) title.setType(type);
        if (cover != null) title.setCover(cover);
        if (synopsis != null) title.setSynopsis(LocalizedString.of(synopsis));
        if (genres != null) title.setGenres(genres);
        if (status != null) title.setStatus(status);
        if (adult != null) title.setAdult(adult);
    }
}
