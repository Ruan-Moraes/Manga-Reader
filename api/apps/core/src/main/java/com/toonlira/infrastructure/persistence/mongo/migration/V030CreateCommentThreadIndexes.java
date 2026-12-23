package com.toonlira.infrastructure.persistence.mongo.migration;

import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;

/**
 * Índices compostos para paginação de raízes e lazy-load de subárvores de
 * comentários profundos (DT-50).
 */
@ChangeUnit(id = "V030-create-comment-thread-indexes", order = "030", author = "toonlira")
public class V030CreateCommentThreadIndexes {
    private static final String COMMENTS = "comments";
    private static final String IDX_TARGET_PARENT_CREATED = "idx_comments_target_parent_created";
    private static final String IDX_PARENT_CREATED = "idx_comments_parent_created";

    private final MongoTemplate mongo;

    public V030CreateCommentThreadIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Execution
    public void execute() {
        mongo.indexOps(COMMENTS).ensureIndex(new Index()
                .on("targetType", Direction.ASC)
                .on("targetId", Direction.ASC)
                .on("parentCommentId", Direction.ASC)
                .on("createdAt", Direction.DESC)
                .named(IDX_TARGET_PARENT_CREATED));

        mongo.indexOps(COMMENTS).ensureIndex(new Index()
                .on("parentCommentId", Direction.ASC)
                .on("createdAt", Direction.ASC)
                .named(IDX_PARENT_CREATED));
    }

    @RollbackExecution
    public void rollback() {
        mongo.indexOps(COMMENTS).dropIndex(IDX_TARGET_PARENT_CREATED);
        mongo.indexOps(COMMENTS).dropIndex(IDX_PARENT_CREATED);
    }
}
