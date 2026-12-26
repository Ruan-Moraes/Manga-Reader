package com.toonlira.application.user.port;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import com.toonlira.domain.user.entity.ReadingProgress;

/**
 * Port de saída — acesso a dados de ReadingProgress (MongoDB).
 */
public interface ReadingProgressRepositoryPort {
    Optional<ReadingProgress> findByUserIdAndTitleIdAndChapterNumber(String userId, String titleId, String chapterNumber);

    ReadingProgress save(ReadingProgress progress);

    /**
     * Progresso mais recente entre todos os capítulos do título, para
     * restaurar "de onde o usuário parou".
     */
    Optional<ReadingProgress> findLatestByUserIdAndTitleId(String userId, String titleId);

    List<ReadingProgress> findAllByUserId(String userId);

    Slice<ReadingProgress> sliceByUserId(String userId, Pageable pageable);

    void deleteAllByUserId(String userId);

    void deleteByTitleId(String titleId);
}
