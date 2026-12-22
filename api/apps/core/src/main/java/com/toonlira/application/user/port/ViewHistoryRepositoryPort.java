package com.toonlira.application.user.port;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import com.toonlira.domain.user.entity.ViewHistory;

/**
 * Port de saída — acesso a dados de ViewHistory (MongoDB).
 */
public interface ViewHistoryRepositoryPort {
    Page<ViewHistory> findByUserIdOrderByViewedAtDesc(String userId, Pageable pageable);

    Optional<ViewHistory> findByUserIdAndTitleId(String userId, String titleId);

    List<ViewHistory> findAllByUserId(String userId);

    Slice<ViewHistory> sliceByUserId(String userId, Pageable pageable);

    ViewHistory save(ViewHistory viewHistory);

    void deleteAllByUserId(String userId);
}
