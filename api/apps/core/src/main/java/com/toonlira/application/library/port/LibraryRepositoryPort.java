package com.toonlira.application.library.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import com.toonlira.domain.library.entity.SavedManga;
import com.toonlira.domain.library.valueobject.ReadingListType;

/**
 * Port de saída — acesso a dados de Library / SavedManga (PostgreSQL).
 */
public interface LibraryRepositoryPort {
    List<SavedManga> findByUserId(UUID userId);

    List<SavedManga> findByUserIdAndList(UUID userId, ReadingListType list);

    Optional<SavedManga> findByUserIdAndTitleId(UUID userId, String titleId);

    SavedManga save(SavedManga savedManga);

    void deleteByUserIdAndTitleId(UUID userId, String titleId);

    /** Remove o título da biblioteca de todos os usuários (limpeza de órfão cross-DB). */
    void deleteByTitleId(String titleId);

    Page<SavedManga> findByUserId(UUID userId, Pageable pageable);

    Slice<SavedManga> sliceByUserId(UUID userId, Pageable pageable);

    Page<SavedManga> findByUserIdAndList(UUID userId, ReadingListType list, Pageable pageable);

    Page<SavedManga> findVisibleByUserId(UUID userId, boolean excludeAdult, Pageable pageable);

    Page<SavedManga> findVisibleByUserIdAndList(UUID userId, ReadingListType list, boolean excludeAdult, Pageable pageable);

    long countByUserIdAndList(UUID userId, ReadingListType list);

    long countVisibleByUserIdAndList(UUID userId, ReadingListType list, boolean excludeAdult);
}
