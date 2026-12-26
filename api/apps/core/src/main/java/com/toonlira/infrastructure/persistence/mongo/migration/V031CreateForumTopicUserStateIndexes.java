package com.toonlira.infrastructure.persistence.mongo.migration;

import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;

/**
 * Índices para persistência de follow/bookmark de tópicos do fórum ({@code forum_topic_user_states}).
 */
@ChangeUnit(id = "V031-create-forum-topic-user-state-indexes", order = "031", author = "toonlira")
public class V031CreateForumTopicUserStateIndexes {
    private static final String COLLECTION = "forum_topic_user_states";
    private static final String IDX_TOPIC_USER_UNIQUE = "idx_forum_topic_user_states_topic_user_uq";
    private static final String IDX_USER_BOOKMARKED = "idx_forum_topic_user_states_user_bookmarked";

    private final MongoTemplate mongo;

    public V031CreateForumTopicUserStateIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Execution
    public void execute() {
        mongo.indexOps(COLLECTION).ensureIndex(new Index()
                .on("topicId", Direction.ASC)
                .on("userId", Direction.ASC)
                .unique()
                .named(IDX_TOPIC_USER_UNIQUE));

        mongo.indexOps(COLLECTION).ensureIndex(new Index()
                .on("userId", Direction.ASC)
                .on("bookmarked", Direction.ASC)
                .on("updatedAt", Direction.DESC)
                .named(IDX_USER_BOOKMARKED));
    }

    @RollbackExecution
    public void rollback() {
        mongo.indexOps(COLLECTION).dropIndex(IDX_TOPIC_USER_UNIQUE);
        mongo.indexOps(COLLECTION).dropIndex(IDX_USER_BOOKMARKED);
    }
}
