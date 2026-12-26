package com.toonlira.application.manga.outbox;

import java.io.IOException;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.toonlira.application.manga.port.TitleVisibilityFlagPort;
import com.toonlira.application.manga.service.TitleAssociationWriter;
import com.toonlira.application.manga.service.TitleReferenceCleaner;
import com.toonlira.application.manga.service.TitleStoreAssociationWriter;
import com.toonlira.application.shared.outbox.CrossDbOutboxHandler;
import com.toonlira.application.shared.outbox.OutboxEnvelope;

import lombok.RequiredArgsConstructor;

/**
 * Aplica no PostgreSQL, em transação única e idempotente, os comandos de
 * sincronização e limpeza originados no outbox transacional do MongoDB (DT-52, DT-72).
 */
@Component
@RequiredArgsConstructor
public class TitleRelationalOutboxHandler implements CrossDbOutboxHandler {
    private final TitleAssociationWriter associationWriter;
    private final TitleStoreAssociationWriter storeAssociationWriter;
    private final TitleReferenceCleaner referenceCleaner;
    private final TitleVisibilityFlagPort visibilityFlagPort;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(String routingKey) {
        return TitleRelationalSyncCommand.ROUTING_KEY.equals(routingKey)
                || TitleRelationalDeleteCommand.ROUTING_KEY.equals(routingKey);
    }

    @Override
    @Transactional("transactionManager")
    public void handle(OutboxEnvelope envelope) {
        if (TitleRelationalSyncCommand.ROUTING_KEY.equals(envelope.routingKey())) {
            TitleRelationalSyncCommand cmd = deserialize(envelope.payloadJson(), TitleRelationalSyncCommand.class);
            visibilityFlagPort.upsert(cmd.titleId(), cmd.adult());
            if (cmd.replaceAuthors() || cmd.replacePublishers()) {
                associationWriter.replace(
                        cmd.titleId(),
                        cmd.replaceAuthors() ? cmd.authors() : null,
                        cmd.replacePublishers() ? cmd.publisherIds() : null
                );
            }
            if (cmd.replaceStores()) {
                storeAssociationWriter.replace(cmd.titleId(), cmd.stores());
            }
            return;
        }

        if (TitleRelationalDeleteCommand.ROUTING_KEY.equals(envelope.routingKey())) {
            TitleRelationalDeleteCommand cmd = deserialize(envelope.payloadJson(), TitleRelationalDeleteCommand.class);
            associationWriter.clear(cmd.titleId());
            referenceCleaner.clear(cmd.titleId());
            visibilityFlagPort.deleteByTitleId(cmd.titleId());
        }
    }

    private <T> T deserialize(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to deserialize cross-DB title command", e);
        }
    }
}
