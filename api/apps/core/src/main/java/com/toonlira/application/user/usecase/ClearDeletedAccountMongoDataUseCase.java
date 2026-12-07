package com.toonlira.application.user.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.user.port.ReadingProgressRepositoryPort;
import com.toonlira.application.user.port.ReleaseFeedViewRepositoryPort;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ClearDeletedAccountMongoDataUseCase {
    private final ClearTrackedHistoryUseCase clearTrackedHistory;
    private final ReadingProgressRepositoryPort readingProgress;
    private final ReleaseFeedViewRepositoryPort releaseFeedViews;

    @Transactional("mongoTransactionManager")
    public void execute(UUID userId) {
        String id = userId.toString();
        clearTrackedHistory.execute(id);
        readingProgress.deleteAllByUserId(id);
        releaseFeedViews.deleteAllByUserId(id);
    }
}
