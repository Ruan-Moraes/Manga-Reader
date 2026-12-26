package com.toonlira.application.user.usecase;

import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.forum.port.ForumTopicUserStateRepositoryPort;
import com.toonlira.application.user.port.ReadingProgressRepositoryPort;
import com.toonlira.application.user.port.ReleaseFeedViewRepositoryPort;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ClearDeletedAccountMongoDataUseCase {
    private final ClearTrackedHistoryUseCase clearTrackedHistory;
    private final ReadingProgressRepositoryPort readingProgress;
    private final ReleaseFeedViewRepositoryPort releaseFeedViews;
    private final ObjectProvider<ForumTopicUserStateRepositoryPort> forumTopicUserStatesProvider;

    @Transactional("mongoTransactionManager")
    public void execute(UUID userId) {
        String id = userId.toString();
        clearTrackedHistory.execute(id);
        readingProgress.deleteAllByUserId(id);
        releaseFeedViews.deleteAllByUserId(id);
        ForumTopicUserStateRepositoryPort forumStates = forumTopicUserStatesProvider.getIfAvailable();
        if (forumStates != null) {
            forumStates.deleteAllByUserId(id);
        }
    }
}
