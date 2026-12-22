package com.toonlira.infrastructure.scheduling;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.application.social.port.SocialGraphPort;
import com.toonlira.application.user.port.AccountCleanupQueue;
import com.toonlira.application.user.usecase.ClearDeletedAccountMongoDataUseCase;
import com.toonlira.shared.constant.CacheNames;

@ExtendWith(MockitoExtension.class)
class AccountCleanupJobTest {
    @Mock
    private AccountCleanupQueue queue;
    @Mock
    private ClearDeletedAccountMongoDataUseCase mongoCleanup;
    @Mock
    private SocialGraphPort socialGraph;
    @Mock
    private CacheInvalidationPort cacheInvalidation;
    @InjectMocks
    private AccountCleanupJob job;

    @Test
    void onlyCompletesAfterBothStoresSucceed() {
        UUID userId = UUID.randomUUID();
        when(queue.findDue(any(Instant.class), anyInt())).thenReturn(List.of(userId));

        job.drainQueue();

        var order = inOrder(mongoCleanup, socialGraph, cacheInvalidation, queue);
        order.verify(mongoCleanup).execute(userId);
        order.verify(socialGraph).removeUser(userId);
        order.verify(cacheInvalidation).clearAfterCommit(CacheNames.USER_SOCIAL_COUNTS);
        order.verify(queue).complete(userId);
    }

    @Test
    void retriesGraphFailuresAndContinuesWithOtherAccounts() {
        UUID toRetry = UUID.randomUUID();
        UUID ready = UUID.randomUUID();
        when(queue.findDue(any(Instant.class), anyInt())).thenReturn(List.of(toRetry, ready));
        doThrow(new IllegalStateException("Neo4j unavailable")).when(socialGraph).removeUser(toRetry);

        job.drainQueue();

        verify(queue).retryAt(eq(toRetry), any(Instant.class));
        verify(queue, never()).complete(toRetry);
        verify(queue).complete(ready);
    }
}
