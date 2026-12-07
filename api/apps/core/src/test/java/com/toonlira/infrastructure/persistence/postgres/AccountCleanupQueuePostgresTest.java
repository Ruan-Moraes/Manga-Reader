package com.toonlira.infrastructure.persistence.postgres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.toonlira.application.user.port.AccountCleanupQueue;
import com.toonlira.domain.user.entity.User;
import com.toonlira.infrastructure.persistence.postgres.adapter.AccountCleanupQueueAdapter;
import com.toonlira.infrastructure.persistence.postgres.repository.UserJpaRepository;

@DataJpaTest
@Tag("testcontainers")
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PostgresTestContainerConfig.class, AccountCleanupQueueAdapter.class})
@TestPropertySource(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect"
})
class AccountCleanupQueuePostgresTest {
    @Autowired
    private AccountCleanupQueue queue;
    @Autowired
    private UserJpaRepository users;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void queueIsTransactionalAndRetriesAreOrdered() {
        UUID userId = newUser().getId();
        queue.enqueue(userId);
        Instant now = Instant.now().plusSeconds(1);
        assertThat(queue.findDue(now, 50)).contains(userId);

        var outsideTransaction = new TransactionTemplate(transactionManager);
        outsideTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        outsideTransaction.executeWithoutResult(status -> assertThat(queue.findDue(now, 50)).doesNotContain(userId));

        Instant retry = now.plusSeconds(60);
        queue.retryAt(userId, retry);
        assertThat(queue.findDue(now, 50)).doesNotContain(userId);
        assertThat(queue.findDue(retry.plusSeconds(1), 50)).contains(userId);

        queue.complete(userId);
        queue.complete(userId);
        assertThat(queue.findDue(retry.plusSeconds(1), 50)).doesNotContain(userId);
    }

    @Test
    void sameAccountRowCoordinatesEmailAndIdLocks() {
        var setup = new TransactionTemplate(transactionManager);
        setup.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        User user = setup.execute(status -> newUser());

        var contender = new TransactionTemplate(transactionManager);
        contender.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            assertThatThrownBy(() -> setup.executeWithoutResult(status -> {
                assertThat(users.findByIdForUpdate(user.getId())).isPresent();
                contender.executeWithoutResult(other -> {
                    jdbc.execute("SET LOCAL lock_timeout = '250ms'");
                    users.findByEmailForUpdate(user.getEmail());
                });
            })).isInstanceOf(PessimisticLockingFailureException.class);
        } finally {
            setup.executeWithoutResult(status -> users.deleteById(user.getId()));
        }
    }

    private User newUser() {
        return users.saveAndFlush(User.builder()
                .name("Teste de limpeza")
                .email("cleanup-" + UUID.randomUUID() + "@example.invalid")
                .passwordHash("test-hash")
                .build());
    }
}
