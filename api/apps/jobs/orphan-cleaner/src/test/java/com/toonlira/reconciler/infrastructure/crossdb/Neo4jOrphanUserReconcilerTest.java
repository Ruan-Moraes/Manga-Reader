package com.toonlira.reconciler.infrastructure.crossdb;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.Neo4jContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@Tag("testcontainers")
@DisplayName("Neo4jOrphanUserReconciler — Postgres+Neo4j IT (DT-48)")
class Neo4jOrphanUserReconcilerTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    static Neo4jContainer<?> neo4j = new Neo4jContainer<>("neo4j:5.26-community")
            .withAdminPassword("test_secret")
            .withStartupTimeout(Duration.ofSeconds(120));

    private static Driver neo4jDriver;
    private static JdbcTemplate jdbc;
    private static Neo4jClient neo4jClient;
    private static Neo4jOrphanUserReconciler reconciler;

    @BeforeAll
    static void wire() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        ds.setDriverClassName("org.postgresql.Driver");
        jdbc = new JdbcTemplate(ds);

        neo4jDriver = GraphDatabase.driver(neo4j.getBoltUrl(), AuthTokens.basic("neo4j", "test_secret"));
        neo4jClient = Neo4jClient.create(neo4jDriver);
        reconciler = new Neo4jOrphanUserReconciler(jdbc, neo4jClient);
    }

    @AfterAll
    static void closeDriver() {
        if (neo4jDriver != null) {
            neo4jDriver.close();
        }
    }

    @BeforeEach
    void reset() {
        jdbc.execute("DROP TABLE IF EXISTS users");
        jdbc.execute("""
                CREATE TABLE users (
                    id UUID PRIMARY KEY,
                    deactivated BOOLEAN NOT NULL DEFAULT FALSE,
                    deactivated_at TIMESTAMP NULL
                )
                """);
        neo4jClient.query("MATCH (n:UserNode) DETACH DELETE n").run();
    }

    @Test
    @DisplayName("Deve remover nós órfãos e desativados (DETACH DELETE) preservando usuários ativos e suas arestas")
    void deveRemoverOrfaosEDesativadosPreservandoAtivos() {
        UUID activeA = UUID.randomUUID();
        UUID activeB = UUID.randomUUID();
        UUID deactivated = UUID.randomUUID();
        UUID deleted = UUID.randomUUID();

        jdbc.update("INSERT INTO users (id, deactivated, deactivated_at) VALUES (?, false, NULL)", activeA);
        jdbc.update("INSERT INTO users (id, deactivated, deactivated_at) VALUES (?, false, NULL)", activeB);
        jdbc.update("INSERT INTO users (id, deactivated, deactivated_at) VALUES (?, true, CURRENT_TIMESTAMP)", deactivated);

        createFollowEdge(activeA, activeB);
        createFollowEdge(activeA, deactivated);
        createFollowEdge(deleted, activeB);

        int removed = reconciler.reconcile();

        assertThat(removed).isEqualTo(2);
        assertThat(countNodes()).isEqualTo(2L);
        assertThat(countFollowEdges()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Guard anti-wipe: aborta sem apagar nós se Postgres reportar 0 usuários ativos")
    void deveAbortarQuandoZeroUsuariosAtivosNoPostgres() {
        UUID someUser = UUID.randomUUID();
        neo4jClient.query("MERGE (:UserNode {userId: $id})")
                .bindAll(Map.of("id", someUser.toString()))
                .run();

        int removed = reconciler.reconcile();

        assertThat(removed).isZero();
        assertThat(countNodes()).isEqualTo(1L);
    }

    private static void createFollowEdge(UUID follower, UUID followee) {
        neo4jClient.query("""
                MERGE (a:UserNode {userId: $a})
                MERGE (b:UserNode {userId: $b})
                MERGE (a)-[:FOLLOWS]->(b)
                """)
                .bindAll(Map.of("a", follower.toString(), "b", followee.toString()))
                .run();
    }

    private static long countNodes() {
        return neo4jClient.query("MATCH (u:UserNode) RETURN count(u) AS total")
                .fetchAs(Long.class)
                .one()
                .orElse(0L);
    }

    private static long countFollowEdges() {
        return neo4jClient.query("MATCH (:UserNode)-[r:FOLLOWS]->(:UserNode) RETURN count(r) AS total")
                .fetchAs(Long.class)
                .one()
                .orElse(0L);
    }
}
