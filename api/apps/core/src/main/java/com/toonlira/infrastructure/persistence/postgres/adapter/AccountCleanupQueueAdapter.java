package com.toonlira.infrastructure.persistence.postgres.adapter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.user.port.AccountCleanupQueue;
import com.toonlira.infrastructure.persistence.postgres.entity.AccountCleanupTask;
import com.toonlira.infrastructure.persistence.postgres.repository.AccountCleanupJpaRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AccountCleanupQueueAdapter implements AccountCleanupQueue {
    private final AccountCleanupJpaRepository repository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(UUID userId) {
        repository.save(new AccountCleanupTask(userId, Instant.now()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findDue(Instant now, int limit) {
        return repository.findDue(now, PageRequest.ofSize(limit));
    }

    @Override
    @Transactional
    public void retryAt(UUID userId, Instant nextAttemptAt) {
        repository.retryAt(userId, nextAttemptAt);
    }

    @Override
    @Transactional
    public void complete(UUID userId) {
        repository.complete(userId);
    }
}
