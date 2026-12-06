package com.toonlira.trending.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class PostgresTrendRecalculationLockTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void releasesLockAfterFailedRecalculation() {
        DataSource primary = connection();
        JdbcTemplate replica = new JdbcTemplate(connection());
        var adapter = new PostgresTrendRecalculationLock(new JdbcTemplate(primary));
        var transaction = new TransactionTemplate(new JdbcTransactionManager(primary));

        assertThatThrownBy(() -> transaction.execute(status -> adapter.execute(() -> {
            assertThat(replica.queryForObject("SELECT pg_try_advisory_xact_lock(17073, 0)", Boolean.class)).isFalse();
            throw new IllegalStateException("recalculation failed");
        }))).isInstanceOf(IllegalStateException.class).hasMessage("recalculation failed");

        assertThat(replica.queryForObject("SELECT pg_try_advisory_xact_lock(17073, 0)", Boolean.class)).isTrue();
    }

    private static DataSource connection() {
        return new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
