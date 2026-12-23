package com.toonlira.application.forum.usecase;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.toonlira.application.comment.port.CommentRepositoryPort;
import com.toonlira.application.forum.port.ForumRepositoryPort;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;
import com.toonlira.domain.forum.entity.ForumTopic;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Busca um tópico do fórum pelo ID com uma fatia inicial limitada de respostas
 * ({@code targetType=FORUM_TOPIC}), evitando carregar threads gigantes em memória (DT-50).
 */
@Service
@RequiredArgsConstructor
public class GetForumTopicByIdUseCase {
    public static final int INITIAL_REPLIES_LIMIT = 20;

    private final ForumRepositoryPort forumRepository;
    private final CommentRepositoryPort commentRepository;

    /** Tópico + respostas iniciais limitadas. */
    public record ForumTopicDetail(ForumTopic topic, List<Comment> replies) {}

    public ForumTopicDetail execute(String id) {
        ForumTopic topic = forumRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ForumTopic", "id", id));

        var initialPageable = PageRequest.of(0, INITIAL_REPLIES_LIMIT, Sort.by(Sort.Direction.ASC, "createdAt"));
        List<Comment> replies = commentRepository
                .findByTargetTypeAndTargetId(CommentTarget.FORUM_TOPIC, id, initialPageable)
                .getContent();

        return new ForumTopicDetail(topic, replies);
    }
}
