package com.toonlira.application.user.port;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AccountCleanupQueue {
    void enqueue(UUID userId);

    List<UUID> findDue(Instant now, int limit);

    void retryAt(UUID userId, Instant nextAttemptAt);

    void complete(UUID userId);
}
