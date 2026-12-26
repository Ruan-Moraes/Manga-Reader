package com.toonlira.presentation.forum.dto;

/**
 * Estado pessoal (follow/bookmark) do usuário autenticado em um tópico do fórum.
 */
public record ForumTopicUserStateResponse(
        String topicId,
        boolean following,
        boolean bookmarked
) {}
