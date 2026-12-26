package com.toonlira.translationgateway.infrastructure.persistence;

import com.toonlira.translationgateway.application.port.GcpBudget;
import com.toonlira.translationgateway.domain.GatewayErrorCode;
import com.toonlira.translationgateway.domain.GatewayException;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
public class JdbcGcpBudget implements GcpBudget {
    private static final Logger LOG = LoggerFactory.getLogger(JdbcGcpBudget.class);
    private static final int LIMIT = 10_000;
    private final JdbcClient jdbc;
    private final TransactionTemplate independent;

    public JdbcGcpBudget(JdbcClient jdbc, PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        independent = new TransactionTemplate(transactions);
        independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public Reservation reserve(int cents) {
        if (cents <= 0) throw new IllegalArgumentException("Invalid GCP reservation");
        if (cents > LIMIT) throw exhausted();
        var month = independent.execute(tx -> jdbc.sql("""
            INSERT INTO gcp_monthly_budget(month_start, currency, reserved_cents)
            VALUES (date_trunc('month', CURRENT_TIMESTAMP AT TIME ZONE 'America/Sao_Paulo')::date, 'BRL', :cost)
            ON CONFLICT (month_start, currency) DO UPDATE
            SET reserved_cents = gcp_monthly_budget.reserved_cents + EXCLUDED.reserved_cents
            WHERE gcp_monthly_budget.reserved_cents <= :limit - EXCLUDED.reserved_cents
            RETURNING month_start
            """).param("cost", cents).param("limit", LIMIT).query(LocalDate.class).optional()
            .orElseThrow(JdbcGcpBudget::exhausted));
        LOG.info("gcp-budget month={} reservedCents={}", month, cents);
        var settled = new AtomicBoolean();
        return actual -> {
            if (actual <= 0) throw new IllegalArgumentException("Invalid GCP charge");
            if (!settled.compareAndSet(false, true)) throw new IllegalStateException("Already settled");
            if (actual == cents) return;
            independent.executeWithoutResult(tx -> {
                int updated = jdbc.sql("""
                    UPDATE gcp_monthly_budget
                    SET reserved_cents = LEAST(:limit, reserved_cents + excess_cents + :delta),
                        excess_cents = GREATEST(0, reserved_cents + excess_cents + :delta - :limit)
                    WHERE month_start = :month AND currency = 'BRL'
                    """).param("limit", LIMIT).param("delta", actual - cents).param("month", month).update();
                if (updated != 1) throw new IllegalStateException("Missing GCP budget");
            });
            LOG.info("gcp-budget month={} adjustmentCents={}", month, actual - cents);
        };
    }

    private static GatewayException exhausted() {
        return new GatewayException(GatewayErrorCode.QUOTA_EXCEEDED, 429, false);
    }
}
