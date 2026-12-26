package com.toonlira.application.forum.usecase;

import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.comment.port.CommentRepositoryPort;
import com.toonlira.application.comment.port.CommentVoteRepositoryPort;
import com.toonlira.application.forum.port.ForumRepositoryPort;
import com.toonlira.application.forum.port.ForumTopicUserStateRepositoryPort;
import com.toonlira.application.forum.port.ForumTopicVoteRepositoryPort;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;
import com.toonlira.domain.forum.entity.ForumTopic;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Remove um tópico do fórum (somente o autor), em cascata: as respostas
 * (comments targetType=FORUM_TOPIC), os votos e os estados de follow/bookmark
 * vão junto — sem FK no Mongo, a cascata é responsabilidade do use case.
 */
@Service
@Transactional("mongoTransactionManager")
@RequiredArgsConstructor
public class DeleteForumTopicUseCase {

    private final ForumRepositoryPort forumRepository;
    private final CommentRepositoryPort commentRepository;
    private final CommentVoteRepositoryPort commentVoteRepository;
    private final ForumTopicVoteRepositoryPort voteRepository;
    private final ObjectProvider<ForumTopicUserStateRepositoryPort> userStateRepositoryProvider;

    public void execute(String topicId, UUID userId) {
        ForumTopic topic = forumRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("ForumTopic", "id", topicId));

        if (!topic.getAuthorId().equals(userId.toString())) {
            throw new BusinessRuleException("Você só pode remover seus próprios tópicos", 403);
        }

        var replyIds = commentRepository.findByTargetTypeAndTargetId(CommentTarget.FORUM_TOPIC, topicId)
                .stream().map(Comment::getId).toList();
        if (!replyIds.isEmpty()) {
            commentVoteRepository.deleteByCommentIdIn(replyIds);
        }

        commentRepository.deleteByTargetTypeAndTargetId(CommentTarget.FORUM_TOPIC, topicId);
        voteRepository.deleteByTopicId(topicId);
        if (userStateRepositoryProvider != null) {
            ForumTopicUserStateRepositoryPort stateRepo = userStateRepositoryProvider.getIfAvailable();
            if (stateRepo != null) {
                stateRepo.deleteByTopicId(topicId);
            }
        }
        forumRepository.deleteById(topicId);
    }
}
