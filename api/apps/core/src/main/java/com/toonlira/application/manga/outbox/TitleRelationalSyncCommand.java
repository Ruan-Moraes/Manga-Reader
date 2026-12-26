package com.toonlira.application.manga.outbox;

import java.util.List;

import com.toonlira.application.manga.usecase.admin.TitleAuthorAssignment;
import com.toonlira.application.manga.usecase.admin.TitleStoreAssignment;

/**
 * Comando durável de sincronização MongoDB → PostgreSQL para junções relacionais
 * e projeção de visibilidade de um {@code Title} (DT-52, DT-72).
 */
public record TitleRelationalSyncCommand(
        String titleId,
        boolean adult,
        boolean replaceAuthors,
        List<TitleAuthorAssignment> authors,
        boolean replacePublishers,
        List<Long> publisherIds,
        boolean replaceStores,
        List<TitleStoreAssignment> stores
) {
    public static final String ROUTING_KEY = "crossdb.title.sync";
}
