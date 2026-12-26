package com.toonlira.application.forum.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.toonlira.application.forum.port.ForumRepositoryPort;
import com.toonlira.application.forum.port.ForumTopicUserStateRepositoryPort;
import com.toonlira.domain.forum.entity.ForumTopic;
import com.toonlira.domain.forum.entity.ForumTopicUserState;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("ToggleForumTopicUserStateUseCase")
class ToggleForumTopicUserStateUseCaseTest {

    @Mock
    private ForumRepositoryPort forumRepository;

    @Mock
    private ForumTopicUserStateRepositoryPort stateRepository;

    @InjectMocks
    private ToggleForumTopicUserStateUseCase useCase;

    @Test
    @DisplayName("Cria estado ao seguir tópico pela primeira vez e remove documento quando follow e bookmark voltam a false")
    void togglesFollowAndDeletesWhenBothFalse() {
        String topicId = "topic-1";
        UUID userId = UUID.randomUUID();
        ForumTopic topic = ForumTopic.builder().id(topicId).title("Discussão").build();

        when(forumRepository.findById(topicId)).thenReturn(Optional.of(topic));
        when(stateRepository.findByTopicIdAndUserId(topicId, userId.toString())).thenReturn(Optional.empty());
        when(stateRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var first = useCase.toggleFollow(topicId, userId);
        assertThat(first.following()).isTrue();
        assertThat(first.bookmarked()).isFalse();

        ForumTopicUserState existing = ForumTopicUserState.builder()
                .topicId(topicId)
                .userId(userId.toString())
                .following(true)
                .bookmarked(false)
                .build();
        when(stateRepository.findByTopicIdAndUserId(topicId, userId.toString())).thenReturn(Optional.of(existing));

        var second = useCase.toggleFollow(topicId, userId);
        assertThat(second.following()).isFalse();
        assertThat(second.bookmarked()).isFalse();
        verify(stateRepository).deleteByTopicIdAndUserId(topicId, userId.toString());
    }

    @Test
    @DisplayName("Preserva following ao alternar bookmark e lança 404 para tópico inexistente")
    void preservesFollowWhenTogglingBookmarkAndThrows404() {
        String topicId = "topic-2";
        UUID userId = UUID.randomUUID();
        ForumTopic topic = ForumTopic.builder().id(topicId).title("Teoria").build();
        ForumTopicUserState existing = ForumTopicUserState.builder()
                .topicId(topicId)
                .userId(userId.toString())
                .following(true)
                .bookmarked(false)
                .build();

        when(forumRepository.findById(topicId)).thenReturn(Optional.of(topic));
        when(stateRepository.findByTopicIdAndUserId(topicId, userId.toString())).thenReturn(Optional.of(existing));
        when(stateRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = useCase.toggleBookmark(topicId, userId);
        assertThat(result.following()).isTrue();
        assertThat(result.bookmarked()).isTrue();

        when(forumRepository.findById("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> useCase.toggleBookmark("missing", userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Reaplica toggle em caso de DuplicateKeyException concorrente no primeiro registro")
    void retriesOnceOnDuplicateKeyException() {
        String topicId = "topic-race";
        UUID userId = UUID.randomUUID();
        ForumTopic topic = ForumTopic.builder().id(topicId).title("Corrida").build();
        ForumTopicUserState concurrentDoc = ForumTopicUserState.builder()
                .topicId(topicId)
                .userId(userId.toString())
                .following(true)
                .bookmarked(false)
                .build();

        when(forumRepository.findById(topicId)).thenReturn(Optional.of(topic));
        when(stateRepository.findByTopicIdAndUserId(topicId, userId.toString()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(concurrentDoc));
        when(stateRepository.save(any()))
                .thenThrow(new DuplicateKeyException("duplicate"))
                .thenAnswer(inv -> inv.getArgument(0));

        var result = useCase.toggleBookmark(topicId, userId);

        assertThat(result.following()).isTrue();
        assertThat(result.bookmarked()).isTrue();
    }
}
