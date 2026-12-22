package com.toonlira.reconciler.infrastructure.crossdb;

import static java.util.stream.Collectors.joining;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Varredura de consistência Postgres × Neo4j (DT-48): remove nós {@code UserNode}
 * (e respectivas arestas {@code FOLLOWS} via {@code DETACH DELETE}) cujo usuário
 * não existe mais ou foi desativado no PostgreSQL.
 * <p>
 * <b>Guard anti-wipe:</b> se existem nós no Neo4j mas o PostgreSQL reporta 0
 * usuários ativos, aborta sem apagar nada para proteger contra banco vazio ou
 * anomalia operacional.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class Neo4jOrphanUserReconciler {
    private static final int BATCH_SIZE = 500;

    private final JdbcTemplate jdbcTemplate;
    private final Neo4jClient neo4jClient;

    public int reconcile() {
        List<String> firstBatch = fetchNextBatch("");
        if (firstBatch.isEmpty()) {
            return 0;
        }

        Long activeUsersCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE deactivated = false AND deactivated_at IS NULL",
                Long.class);
        if (activeUsersCount == null || activeUsersCount == 0L) {
            log.warn("Varredura Neo4j abortada: {}+ nós UserNode presentes, mas 0 usuários ativos no Postgres "
                    + "(guard anti-wipe). Nenhum nó removido.", firstBatch.size());
            return 0;
        }

        int totalRemoved = 0;
        List<String> batch = firstBatch;
        while (!batch.isEmpty()) {
            String lastUserId = batch.getLast();
            List<String> orphans = findOrphans(batch);
            if (!orphans.isEmpty()) {
                detachDelete(orphans);
                totalRemoved += orphans.size();
            }
            if (batch.size() < BATCH_SIZE) {
                break;
            }
            batch = fetchNextBatch(lastUserId);
        }

        return totalRemoved;
    }

    private List<String> fetchNextBatch(String afterUserId) {
        return neo4jClient.query("""
                MATCH (u:UserNode)
                WHERE u.userId IS NOT NULL AND u.userId > $afterUserId
                RETURN u.userId AS userId
                ORDER BY u.userId ASC
                LIMIT $limit
                """)
                .bindAll(Map.of("afterUserId", afterUserId, "limit", (long) BATCH_SIZE))
                .fetchAs(String.class)
                .mappedBy((typeSystem, record) -> record.get("userId").asString())
                .all()
                .stream()
                .toList();
    }

    private List<String> findOrphans(List<String> candidateUserIds) {
        List<UUID> validUuids = new ArrayList<>(candidateUserIds.size());
        List<String> orphans = new ArrayList<>();

        for (String raw : candidateUserIds) {
            try {
                validUuids.add(UUID.fromString(raw));
            } catch (IllegalArgumentException e) {
                orphans.add(raw);
            }
        }

        if (validUuids.isEmpty()) {
            return orphans;
        }

        String placeholders = validUuids.stream().map(u -> "?").collect(joining(","));
        List<String> activeInPostgres = jdbcTemplate.queryForList(
                "SELECT id::text FROM users WHERE deactivated = false AND deactivated_at IS NULL AND id IN (" + placeholders + ")",
                String.class,
                validUuids.toArray());

        Set<String> activeSet = new HashSet<>(activeInPostgres);
        for (UUID candidate : validUuids) {
            String normalized = candidate.toString();
            if (!activeSet.contains(normalized)) {
                orphans.add(normalized);
            }
        }

        return orphans;
    }

    private void detachDelete(List<String> orphanUserIds) {
        neo4jClient.query("""
                UNWIND $ids AS uid
                MATCH (u:UserNode {userId: uid})
                DETACH DELETE u
                """)
                .bindAll(Map.of("ids", orphanUserIds))
                .run();
    }
}
