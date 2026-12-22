package com.toonlira.infrastructure.persistence.postgres.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.toonlira.application.shared.outbox.OutboxStatus;
import com.toonlira.infrastructure.persistence.postgres.entity.OutboxEventJpaEntity;

public interface OutboxEventJpaRepository extends JpaRepository<OutboxEventJpaEntity, UUID> {

    @Modifying
    @Query("""
            update OutboxEventJpaEntity e
            set e.status = com.toonlira.application.shared.outbox.OutboxStatus.PUBLISHED,
                e.publishedAt = :publishedAt,
                e.lockedUntil = null,
                e.lastError = null
            where e.id = :id
            """)
    void markPublished(@Param("id") UUID id, @Param("publishedAt") Instant publishedAt);

    @Modifying
    @Query("""
            update OutboxEventJpaEntity e
            set e.status = :status,
                e.attempts = :attempts,
                e.nextAttemptAt = :nextAttemptAt,
                e.lockedUntil = null,
                e.lastError = :lastError
            where e.id = :id
            """)
    void recordFailure(@Param("id") UUID id,
                       @Param("status") OutboxStatus status,
                       @Param("attempts") int attempts,
                       @Param("nextAttemptAt") Instant nextAttemptAt,
                       @Param("lastError") String lastError);

    @Modifying
    @Query("""
            delete from OutboxEventJpaEntity e
            where e.status = com.toonlira.application.shared.outbox.OutboxStatus.PUBLISHED
              and e.publishedAt < :cutoff
            """)
    int purgePublishedBefore(@Param("cutoff") Instant cutoff);
}
