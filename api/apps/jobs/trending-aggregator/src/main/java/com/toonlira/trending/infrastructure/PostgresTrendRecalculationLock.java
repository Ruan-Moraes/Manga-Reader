package com.toonlira.trending.infrastructure;

import java.util.function.IntSupplier;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.trending.application.port.TrendRecalculationLock;

@Component
public class PostgresTrendRecalculationLock implements TrendRecalculationLock {
    private final JdbcTemplate jdbc;

    public PostgresTrendRecalculationLock(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public int execute(IntSupplier recalculation) {
        // PostgreSQL releases the advisory lock on commit, rollback or disconnect.
        jdbc.execute("SELECT pg_advisory_xact_lock(17073, 0)");
        return recalculation.getAsInt();
    }
}
