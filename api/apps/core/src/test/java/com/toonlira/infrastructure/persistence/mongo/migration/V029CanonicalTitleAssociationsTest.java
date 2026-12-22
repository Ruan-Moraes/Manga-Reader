package com.toonlira.infrastructure.persistence.mongo.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import com.mongodb.client.MongoClients;
import com.toonlira.testing.mongo.Mongo8TestContainerFactory;

@Tag("testcontainers")
@DisplayName("V029CreateMongoOutboxAndCanonicalTitleAssociations — Cross-DB IT (DT-52, DT-69, DT-72)")
class V029CanonicalTitleAssociationsTest {

    @Test
    @DisplayName("Faz backfill de author/artist/publisher legados para o Postgres, cria flags adult e remove campos texto do Mongo")
    void backfillsLegacyCreditsAndUnsetsMongoTextFieldsIdempotently() {
        try (var postgres = new PostgreSQLContainer<>("postgres:17-alpine");
             var mongo = Mongo8TestContainerFactory.create()) {
            postgres.start();
            mongo.start();

            var dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            Flyway.configure()
                    .dataSource(dataSource)
                    .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                    .load()
                    .migrate();

            var jdbc = new JdbcTemplate(dataSource);
            var mongoTemplate = new MongoTemplate(MongoClients.create(mongo.getReplicaSetUrl()), "toonlira_v029_it");

            mongoTemplate.getCollection("titles").insertMany(List.of(
                    new Document("_id", "legacy-1")
                            .append("author", "Kentaro Miura")
                            .append("artist", "Kentaro Miura")
                            .append("publisher", "Hakusensha")
                            .append("adult", true),
                    new Document("_id", "legacy-2")
                            .append("author", "Takehiko Inoue")
                            .append("publisher", "Shueisha")
                            .append("adult", false)
            ));

            var migration = new V029CreateMongoOutboxAndCanonicalTitleAssociations(mongoTemplate, jdbc);
            migration.execute();
            // Segunda execução deve ser 100% idempotente.
            migration.execute();

            Document doc1 = mongoTemplate.getCollection("titles")
                    .find(new Document("_id", "legacy-1")).first();
            assertThat(doc1).isNotNull();
            assertThat(doc1.containsKey("author")).isFalse();
            assertThat(doc1.containsKey("artist")).isFalse();
            assertThat(doc1.containsKey("publisher")).isFalse();

            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM title_authors WHERE title_id = 'legacy-1'", Integer.class))
                    .isEqualTo(2);
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM title_publishers WHERE title_id = 'legacy-1'", Integer.class))
                    .isEqualTo(1);
            assertThat(jdbc.queryForObject(
                    "SELECT adult FROM title_visibility_flags WHERE title_id = 'legacy-1'", Boolean.class))
                    .isTrue();
            assertThat(jdbc.queryForObject(
                    "SELECT adult FROM title_visibility_flags WHERE title_id = 'legacy-2'", Boolean.class))
                    .isFalse();
        }
    }
}
