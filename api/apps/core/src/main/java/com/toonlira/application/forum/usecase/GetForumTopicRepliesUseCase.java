package com.toonlira.application.forum.usecase;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.toonlira.application.comment.port.CommentRepositoryPort;
import com.toonlira.application.forum.port.ForumRepositoryPort;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Lista paginada de respostas de um tópico do fórum (DT-50).
 */
@Service
@RequiredArgsConstructor
public class GetForumTopicRepliesUseCase {
    private final ForumRepositoryPort forumRepository;
    private final CommentRepositoryPort commentRepository;

    public Page<Comment> execute(String topicId, Pageable pageable) {
        forumRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("ForumTopic", "id", topicId));

        return commentRepository.findByTargetTypeAndTargetId(CommentTarget.FORUM_TOPIC, topicId, pageable);
    }
}
