package com.toonlira.infrastructure.persistence.postgres.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.toonlira.infrastructure.persistence.postgres.entity.AccountCleanupTask;

public interface AccountCleanupJpaRepository extends JpaRepository<AccountCleanupTask, UUID> {
    @Query("""
            select task.userId from AccountCleanupTask task
            where task.nextAttemptAt <= :now
            order by task.nextAttemptAt, task.userId
            """)
    List<UUID> findDue(@Param("now") Instant now, Pageable pageable);

    @Modifying
    @Query("""
            update AccountCleanupTask task set task.nextAttemptAt = :nextAttemptAt
            where task.userId = :userId and task.nextAttemptAt < :nextAttemptAt
            """)
    void retryAt(@Param("userId") UUID userId, @Param("nextAttemptAt") Instant nextAttemptAt);

    @Modifying
    @Query("delete from AccountCleanupTask task where task.userId = :userId")
    void complete(@Param("userId") UUID userId);
}
