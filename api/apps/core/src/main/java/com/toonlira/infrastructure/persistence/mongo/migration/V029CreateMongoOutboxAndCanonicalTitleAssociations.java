package com.toonlira.infrastructure.persistence.mongo.migration;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.CompoundIndexDefinition;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.jdbc.core.JdbcTemplate;

import com.toonlira.infrastructure.persistence.mongo.document.MongoOutboxDocument;
import com.toonlira.shared.domain.Slugs;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;
import lombok.extern.slf4j.Slf4j;

/**
 * Mongock V029 — cria os índices da coleção {@code outbox_events} (DT-69),
 * sincroniza {@code title_visibility_flags} (DT-72) e promove as junções
 * relacionais {@code title_authors}/{@code title_publishers} a única fonte
 * canônica removendo os campos texto legados {@code author}/{@code artist}/
 * {@code publisher} de {@code titles} após backfill idempotente (DT-52).
 */
@Slf4j
@ChangeUnit(id = "V029-mongo-outbox-and-canonical-title-associations", order = "029", author = "toonlira")
public class V029CreateMongoOutboxAndCanonicalTitleAssociations {
    static final String IDX_OUTBOX_PENDING = "idx_mongo_outbox_pending_due";
    static final String IDX_OUTBOX_TTL = "idx_mongo_outbox_published_ttl";

    private final MongoTemplate mongoTemplate;
    private final JdbcTemplate jdbcTemplate;

    public V029CreateMongoOutboxAndCanonicalTitleAssociations(MongoTemplate mongoTemplate, JdbcTemplate jdbcTemplate) {
        this.mongoTemplate = mongoTemplate;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Execution
    public void execute() {
        ensureOutboxIndexes();

        boolean hasRelationalTables = tableExists("authors")
                && tableExists("publishers")
                && tableExists("title_authors")
                && tableExists("title_publishers");
        boolean hasVisibilityTable = tableExists("title_visibility_flags");

        Map<String, Long> authorCache = new HashMap<>();
        Map<String, Long> publisherCache = new HashMap<>();
        int titlesBackfilled = 0;

        for (Document doc : mongoTemplate.getCollection("titles").find()) {
            String titleId = stringifyId(doc.get("_id"));
            if (titleId == null || titleId.isBlank()) {
                continue;
            }
            if (hasVisibilityTable) {
                boolean adult = Boolean.TRUE.equals(doc.getBoolean("adult"));
                upsertVisibilityFlag(titleId, adult);
            }
            if (hasRelationalTables) {
                boolean hadText = backfillTitleCredits(titleId, doc, authorCache, publisherCache);
                if (hadText) {
                    titlesBackfilled++;
                }
            }
        }

        if (hasRelationalTables) {
            var result = mongoTemplate.getCollection("titles").updateMany(
                    new Document(),
                    new Document("$unset", new Document("author", "")
                            .append("artist", "")
                            .append("publisher", "")));
            log.info("V029 — {} títulos tiveram créditos backfilled; {} documentos limpos de author/artist/publisher.",
                    titlesBackfilled, result.getModifiedCount());
        }
    }

    @RollbackExecution
    public void rollback() {
        var indexOps = mongoTemplate.indexOps(MongoOutboxDocument.COLLECTION);
        indexOps.getIndexInfo().forEach(info -> {
            if (IDX_OUTBOX_PENDING.equals(info.getName()) || IDX_OUTBOX_TTL.equals(info.getName())) {
                indexOps.dropIndex(info.getName());
            }
        });
    }

    private void ensureOutboxIndexes() {
        var ops = mongoTemplate.indexOps(MongoOutboxDocument.COLLECTION);
        ops.ensureIndex(new CompoundIndexDefinition(
                new Document("status", 1).append("nextAttemptAt", 1).append("lockedUntil", 1))
                .named(IDX_OUTBOX_PENDING));
        ops.ensureIndex(new Index()
                .on("publishedAt", Sort.Direction.ASC)
                .expire(Duration.ofDays(7))
                .named(IDX_OUTBOX_TTL));
    }

    private boolean backfillTitleCredits(
            String titleId,
            Document doc,
            Map<String, Long> authorCache,
            Map<String, Long> publisherCache) {
        String author = normalize(doc.getString("author"));
        String artist = normalize(doc.getString("artist"));
        String publisher = normalize(doc.getString("publisher"));

        if (author != null) {
            Long authorId = resolveOrInsertAuthor(author, authorCache);
            insertTitleAuthorIfMissing(titleId, authorId, "AUTHOR");
        }
        if (artist != null) {
            Long artistId = resolveOrInsertAuthor(artist, authorCache);
            insertTitleAuthorIfMissing(titleId, artistId, "ARTIST");
        }
        if (publisher != null) {
            Long publisherId = resolveOrInsertPublisher(publisher, publisherCache);
            insertTitlePublisherIfMissing(titleId, publisherId);
        }
        return author != null || artist != null || publisher != null;
    }

    private Long resolveOrInsertAuthor(String name, Map<String, Long> cache) {
        return cache.computeIfAbsent(name.toLowerCase(), key -> {
            List<Long> existing = jdbcTemplate.queryForList(
                    "SELECT id FROM authors WHERE LOWER(name) = LOWER(?) LIMIT 1", Long.class, name);
            if (!existing.isEmpty()) {
                return existing.get(0);
            }
            String slug = Slugs.unique(name, candidate -> {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM authors WHERE slug = ?", Integer.class, candidate);
                return count != null && count > 0;
            });
            return jdbcTemplate.queryForObject(
                    "INSERT INTO authors (name, slug, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id",
                    Long.class, name, slug);
        });
    }

    private Long resolveOrInsertPublisher(String name, Map<String, Long> cache) {
        return cache.computeIfAbsent(name.toLowerCase(), key -> {
            List<Long> existing = jdbcTemplate.queryForList(
                    "SELECT id FROM publishers WHERE LOWER(name) = LOWER(?) LIMIT 1", Long.class, name);
            if (!existing.isEmpty()) {
                return existing.get(0);
            }
            String slug = Slugs.unique(name, candidate -> {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM publishers WHERE slug = ?", Integer.class, candidate);
                return count != null && count > 0;
            });
            return jdbcTemplate.queryForObject(
                    "INSERT INTO publishers (name, slug, created_at, updated_at) VALUES (?, ?, now(), now()) RETURNING id",
                    Long.class, name, slug);
        });
    }

    private void insertTitleAuthorIfMissing(String titleId, Long authorId, String role) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM title_authors WHERE title_id = ? AND author_id = ? AND role = ?",
                Integer.class, titleId, authorId, role);
        if (count == null || count == 0) {
            jdbcTemplate.update(
                    "INSERT INTO title_authors (title_id, author_id, role) VALUES (?, ?, ?)",
                    titleId, authorId, role);
        }
    }

    private void insertTitlePublisherIfMissing(String titleId, Long publisherId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM title_publishers WHERE title_id = ? AND publisher_id = ?",
                Integer.class, titleId, publisherId);
        if (count == null || count == 0) {
            jdbcTemplate.update(
                    "INSERT INTO title_publishers (title_id, publisher_id) VALUES (?, ?)",
                    titleId, publisherId);
        }
    }

    private void upsertVisibilityFlag(String titleId, boolean adult) {
        jdbcTemplate.update("""
                INSERT INTO title_visibility_flags (title_id, adult, updated_at)
                VALUES (?, ?, now())
                ON CONFLICT (title_id) DO UPDATE SET adult = EXCLUDED.adult, updated_at = now()
                """, titleId, adult);
    }

    private boolean tableExists(String tableName) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE UPPER(table_name) = UPPER(?)
                """, Integer.class, tableName);
        return count != null && count > 0;
    }

    private static String stringifyId(Object id) {
        if (id == null) return null;
        return id instanceof ObjectId oid ? oid.toHexString() : String.valueOf(id);
    }

    private static String normalize(String value) {
        if (value == null) return null;
        String cleaned = value.trim().replaceAll("\\s+", " ");
        return cleaned.isEmpty() ? null : cleaned;
    }
}
