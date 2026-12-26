package com.toonlira.infrastructure.persistence.postgres;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.toonlira.application.library.port.LibraryRepositoryPort;
import com.toonlira.application.manga.port.TitleVisibilityFlagPort;
import com.toonlira.domain.library.entity.SavedManga;
import com.toonlira.domain.library.valueobject.ReadingListType;
import com.toonlira.domain.user.entity.User;
import com.toonlira.infrastructure.persistence.postgres.adapter.LibraryRepositoryAdapter;
import com.toonlira.infrastructure.persistence.postgres.adapter.TitleVisibilityFlagAdapter;
import com.toonlira.infrastructure.persistence.postgres.repository.UserJpaRepository;

import jakarta.persistence.EntityManager;

@DataJpaTest
@Tag("testcontainers")
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        PostgresTestContainerConfig.class,
        LibraryRepositoryAdapter.class,
        TitleVisibilityFlagAdapter.class,
        LibraryAdultPaginationPostgresTest.ClockTestConfig.class
})
@TestPropertySource(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@DisplayName("Library SQL Adult Pagination — PostgreSQL IT (DT-72)")
class LibraryAdultPaginationPostgresTest {

    @TestConfiguration
    static class ClockTestConfig {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired
    private LibraryRepositoryPort libraryRepository;

    @Autowired
    private TitleVisibilityFlagPort visibilityFlags;

    @Autowired
    private UserJpaRepository users;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("Pagina em SQL no modo HIDE mantendo totalElements exato, hidratação de adult e sem N+1")
    void paginatesVisibleLibraryInSqlWithoutInMemoryFilteringOrNPlusOne() {
        User user = users.saveAndFlush(User.builder()
                .name("Library Reader")
                .email("lib-" + UUID.randomUUID() + "@example.invalid")
                .passwordHash("hash")
                .build());

        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 10, 0);
        // 3 títulos seguros + 2 adultos intercalados
        saveEntry(user, "t-safe-1", false, ReadingListType.LENDO, base.plusMinutes(1));
        saveEntry(user, "t-adult-1", true, ReadingListType.LENDO, base.plusMinutes(2));
        saveEntry(user, "t-safe-2", false, ReadingListType.LENDO, base.plusMinutes(3));
        saveEntry(user, "t-adult-2", true, ReadingListType.QUERO_LER, base.plusMinutes(4));
        saveEntry(user, "t-safe-3", false, ReadingListType.LENDO, base.plusMinutes(5));
        entityManager.flush();
        entityManager.clear();

        Statistics stats = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        var pageReq = PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "savedAt"));
        Page<SavedManga> hidePage = libraryRepository.findVisibleByUserId(user.getId(), true, pageReq);

        assertThat(hidePage.getTotalElements()).isEqualTo(3);
        assertThat(hidePage.getTotalPages()).isEqualTo(2);
        assertThat(hidePage.getContent()).extracting(SavedManga::getTitleId)
                .containsExactly("t-safe-3", "t-safe-2");
        assertThat(hidePage.getContent()).allMatch(item -> !item.isAdult());
        // No máximo 2 queries SQL (1 SELECT paginada + 1 COUNT), nunca proporcional à coleção inteira (sem N+1).
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);

        Page<SavedManga> showPage = libraryRepository.findVisibleByUserId(user.getId(), false, pageReq);
        assertThat(showPage.getTotalElements()).isEqualTo(5);
        assertThat(showPage.getContent()).extracting(SavedManga::getTitleId)
                .containsExactly("t-safe-3", "t-adult-2");
        assertThat(showPage.getContent().get(0).isAdult()).isFalse();
        assertThat(showPage.getContent().get(1).isAdult()).isTrue();

        Page<SavedManga> listHidePage = libraryRepository.findVisibleByUserIdAndList(
                user.getId(), ReadingListType.LENDO, true, PageRequest.of(0, 10));
        assertThat(listHidePage.getTotalElements()).isEqualTo(3);
    }

    private void saveEntry(User user, String titleId, boolean adult, ReadingListType list, LocalDateTime savedAt) {
        visibilityFlags.upsert(titleId, adult);
        SavedManga saved = libraryRepository.save(SavedManga.builder()
                .user(user)
                .titleId(titleId)
                .name("Title " + titleId)
                .list(list)
                .build());
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE user_libraries SET saved_at = :savedAt WHERE id = :id")
                .setParameter("savedAt", savedAt)
                .setParameter("id", saved.getId())
                .executeUpdate();
    }
}
