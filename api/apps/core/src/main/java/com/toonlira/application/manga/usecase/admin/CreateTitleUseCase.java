package com.toonlira.application.manga.usecase.admin;

import java.util.HashSet;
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
import com.toonlira.shared.domain.SearchText;
import com.toonlira.shared.domain.i18n.LocalizedString;

import lombok.RequiredArgsConstructor;

/**
 * Cria um novo título (admin).
 * <p>
 * Autores, artistas, editoras e lojas têm fonte canônica única nas tabelas
 * relacionais do PostgreSQL e são sincronizados de forma durável via outbox
 * transacional do MongoDB (DT-52, DT-69, DT-72).
 */
@Service
@Transactional("mongoTransactionManager")
@RequiredArgsConstructor
public class CreateTitleUseCase {
    private final TitleRepositoryPort titleRepository;
    private final GenreValidator genreValidator;
    private final TitleAssociationWriter associationWriter;
    private final TitleStoreAssociationWriter storeAssociationWriter;
    private final OutboxCommandPort outboxCommands;
    private final CacheInvalidationPort cacheInvalidation;

    public Title execute(Map<String, String> name, String type, String cover,
                         Map<String, String> synopsis, List<String> genres,
                         String status, boolean adult) {
        return execute(name, type, cover, synopsis, genres, status, adult, null, null, null, null);
    }

    public Title execute(Map<String, String> name, String type, String cover,
                         Map<String, String> synopsis, List<String> genres,
                         String status, boolean adult,
                         List<TitleAlias> aliases,
                         List<TitleAuthorAssignment> authors,
                         List<Long> publisherIds,
                         List<TitleStoreAssignment> stores) {
        validateAliases(aliases);
        genreValidator.validate(genres);
        associationWriter.validateReferences(authors, publisherIds);
        storeAssociationWriter.validateReferences(stores);

        Title title = titleRepository.save(Title.builder()
                .name(toLocalized(name))
                .aliases(aliases != null ? aliases : List.of())
                .type(type)
                .cover(cover)
                .synopsis(toLocalized(synopsis))
                .genres(genres != null ? genres : List.of())
                .status(status)
                .adult(adult)
                .build());

        outboxCommands.enqueueCrossDb(
                TitleRelationalSyncCommand.ROUTING_KEY,
                new TitleRelationalSyncCommand(
                        title.getId(),
                        title.isAdult(),
                        authors != null,
                        authors,
                        publisherIds != null,
                        publisherIds,
                        stores != null,
                        stores));

        cacheInvalidation.evictAfterCommit(CacheNames.TITLE, title.getId());
        cacheInvalidation.clearAfterCommit(CacheNames.PUBLIC_STATS);
        return title;
    }

    private static LocalizedString toLocalized(Map<String, String> map) {
        return (map == null || map.isEmpty()) ? LocalizedString.empty() : LocalizedString.of(map);
    }

    static void validateAliases(List<TitleAlias> aliases) {
        if (aliases == null) return;
        if (aliases.size() > 20) throw new IllegalArgumentException("At most 20 title aliases are allowed");
        var normalized = new HashSet<String>();
        for (var alias : aliases) {
            if (alias == null || alias.getType() == null || alias.getName() == null
                    || alias.getName().isBlank()
                    || !normalized.add(SearchText.normalize(alias.getName()))) {
                throw new IllegalArgumentException("Title aliases must be non-empty and unique");
            }
            alias.setName(alias.getName().trim());
        }
    }
}
