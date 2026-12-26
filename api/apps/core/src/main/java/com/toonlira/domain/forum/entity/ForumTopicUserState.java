package com.toonlira.domain.forum.entity;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Estado pessoal (follow/bookmark) de um usuário em um tópico do fórum (MongoDB).
 * <p>
 * BCNF: chave candidata composta {@code (topicId, userId) -> {following, bookmarked, updatedAt}}.
 */
@Document(collection = "forum_topic_user_states")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ForumTopicUserState {
    @Id
    private String id;

    private String topicId;

    private String userId;

    private boolean following;

    private boolean bookmarked;

    private Instant updatedAt;
}
