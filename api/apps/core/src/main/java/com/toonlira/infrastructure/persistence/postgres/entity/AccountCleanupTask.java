package com.toonlira.infrastructure.persistence.postgres.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "account_cleanup_queue")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountCleanupTask {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    public AccountCleanupTask(UUID userId, Instant nextAttemptAt) {
        this.userId = userId;
        this.nextAttemptAt = nextAttemptAt;
    }
}
