package com.toonlira.presentation.comment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * DTO de comentário unificado retornado ao frontend.
 * <p>
 * {@code targetType}/{@code targetId} identificam o alvo (obra, capítulo,
 * notícia, resenha ou tópico de fórum). {@code replyCount} informa a contagem
 * de respostas filhas diretas para expansão lazy-loaded (DT-50).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommentResponse(
        String id,
        String targetType,
        String targetId,
        String parentCommentId,
        String userId,
        String userName,
        String userPhoto,
        boolean isHighlighted,
        boolean edited,
        String createdAt,
        String updatedAt,
        String textContent,
        String imageContent,
        long upvotes,
        long downvotes,
        long replyCount
) {}
