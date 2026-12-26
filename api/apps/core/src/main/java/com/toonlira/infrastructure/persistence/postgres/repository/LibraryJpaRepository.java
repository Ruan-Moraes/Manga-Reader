package com.toonlira.infrastructure.persistence.postgres.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.toonlira.domain.library.entity.SavedManga;
import com.toonlira.domain.library.valueobject.ReadingListType;

/**
 * Spring Data JPA repository para a biblioteca do usuário.
 */
public interface LibraryJpaRepository extends JpaRepository<SavedManga, UUID> {
    List<SavedManga> findByUserId(UUID userId);

    List<SavedManga> findByUserIdAndList(UUID userId, ReadingListType list);

    Optional<SavedManga> findByUserIdAndTitleId(UUID userId, String titleId);

    void deleteByUserIdAndTitleId(UUID userId, String titleId);

    /** Remove o título da biblioteca de todos os usuários (limpeza de órfão cross-DB). */
    @Modifying
    @Query("DELETE FROM SavedManga s WHERE s.titleId = :titleId")
    int deleteByTitleId(@Param("titleId") String titleId);

    Page<SavedManga> findByUserId(UUID userId, Pageable pageable);

    Slice<SavedManga> findSliceByUserId(UUID userId, Pageable pageable);

    Page<SavedManga> findByUserIdAndList(UUID userId, ReadingListType list, Pageable pageable);

    long countByUserIdAndList(UUID userId, ReadingListType list);

    @Query(
            value = """
                    SELECT s, COALESCE(f.adult, false)
                    FROM SavedManga s
                    LEFT JOIN TitleVisibilityFlag f ON f.titleId = s.titleId
                    WHERE s.user.id = :userId
                      AND (:excludeAdult = false OR COALESCE(f.adult, false) = false)
                    """,
            countQuery = """
                    SELECT COUNT(s)
                    FROM SavedManga s
                    LEFT JOIN TitleVisibilityFlag f ON f.titleId = s.titleId
                    WHERE s.user.id = :userId
                      AND (:excludeAdult = false OR COALESCE(f.adult, false) = false)
                    """
    )
    Page<Object[]> findVisibleRowsByUserId(@Param("userId") UUID userId,
                                           @Param("excludeAdult") boolean excludeAdult,
                                           Pageable pageable);

    @Query(
            value = """
                    SELECT s, COALESCE(f.adult, false)
                    FROM SavedManga s
                    LEFT JOIN TitleVisibilityFlag f ON f.titleId = s.titleId
                    WHERE s.user.id = :userId
                      AND s.list = :list
                      AND (:excludeAdult = false OR COALESCE(f.adult, false) = false)
                    """,
            countQuery = """
                    SELECT COUNT(s)
                    FROM SavedManga s
                    LEFT JOIN TitleVisibilityFlag f ON f.titleId = s.titleId
                    WHERE s.user.id = :userId
                      AND s.list = :list
                      AND (:excludeAdult = false OR COALESCE(f.adult, false) = false)
                    """
    )
    Page<Object[]> findVisibleRowsByUserIdAndList(@Param("userId") UUID userId,
                                                  @Param("list") ReadingListType list,
                                                  @Param("excludeAdult") boolean excludeAdult,
                                                  Pageable pageable);

    @Query("""
            SELECT COUNT(s)
            FROM SavedManga s
            LEFT JOIN TitleVisibilityFlag f ON f.titleId = s.titleId
            WHERE s.user.id = :userId
              AND s.list = :list
              AND (:excludeAdult = false OR COALESCE(f.adult, false) = false)
            """)
    long countVisibleByUserIdAndList(@Param("userId") UUID userId,
                                     @Param("list") ReadingListType list,
                                     @Param("excludeAdult") boolean excludeAdult);
}
