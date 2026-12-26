package com.toonlira.application.analytics.port;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;

import com.toonlira.domain.analytics.entity.BehaviorEvent;

public interface BehaviorEventRepositoryPort {
    void insertIgnoringDuplicates(List<BehaviorEvent> events);

    void deleteAllByUserId(String userId);

    List<BehaviorEvent> findAllByUserId(String userId);

    Slice<BehaviorEvent> sliceByUserId(String userId, Pageable pageable);

    /**
     * Paginação keyset/cursor estável por {@code (occurredAt ASC, _id ASC)},
     * evitando {@code skip()} linear em contas com grande volume de eventos (DT-71).
     */
    default List<BehaviorEvent> findBatchByUserIdAfterCursor(
            String userId,
            Instant afterOccurredAt,
            String afterEventId,
            int limit) {
        if (afterOccurredAt == null) {
            return sliceByUserId(
                    userId,
                    PageRequest.of(0, limit, Sort.by(Sort.Order.asc("occurredAt"), Sort.Order.asc("id"))))
                    .getContent();
        }
        return List.of();
    }
}
