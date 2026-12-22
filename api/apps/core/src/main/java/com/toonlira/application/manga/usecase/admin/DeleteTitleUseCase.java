package com.toonlira.application.manga.usecase.admin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.manga.outbox.TitleRelationalDeleteCommand;
import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.shared.outbox.OutboxCommandPort;
import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.application.user.port.ReadingProgressRepositoryPort;
import com.toonlira.shared.constant.CacheNames;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Exclui um título (admin), limpa o progresso de leitura na mesma transação
 * MongoDB e enfileira a limpeza relacional durável no PostgreSQL via outbox (DT-52, DT-72).
 */
@Service
@Transactional("mongoTransactionManager")
@RequiredArgsConstructor
public class DeleteTitleUseCase {
    private final TitleRepositoryPort titleRepository;
    private final ReadingProgressRepositoryPort readingProgressRepository;
    private final OutboxCommandPort outboxCommands;
    private final CacheInvalidationPort cacheInvalidation;

    public void execute(String titleId) {
        titleRepository.findById(titleId)
                .orElseThrow(() -> new ResourceNotFoundException("Title", "id", titleId));

        readingProgressRepository.deleteByTitleId(titleId);
        titleRepository.deleteById(titleId);

        outboxCommands.enqueueCrossDb(
                TitleRelationalDeleteCommand.ROUTING_KEY,
                new TitleRelationalDeleteCommand(titleId));

        cacheInvalidation.evictAfterCommit(CacheNames.TITLE, titleId);
        cacheInvalidation.clearAfterCommit(CacheNames.PUBLIC_STATS);
    }
}
