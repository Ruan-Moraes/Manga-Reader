package com.toonlira.infrastructure.persistence.postgres.adapter;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.manga.port.TitleVisibilityFlagPort;
import com.toonlira.infrastructure.persistence.postgres.entity.TitleVisibilityFlag;
import com.toonlira.infrastructure.persistence.postgres.repository.TitleVisibilityFlagJpaRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TitleVisibilityFlagAdapter implements TitleVisibilityFlagPort {
    private final TitleVisibilityFlagJpaRepository repository;
    private final Clock clock;

    @Override
    @Transactional
    public void upsert(String titleId, boolean adult) {
        if (titleId == null || titleId.isBlank()) {
            return;
        }
        Instant now = clock.instant();
        TitleVisibilityFlag flag = repository.findById(titleId)
                .map(existing -> {
                    existing.setAdult(adult);
                    existing.setUpdatedAt(now);
                    return existing;
                })
                .orElseGet(() -> TitleVisibilityFlag.builder()
                        .titleId(titleId)
                        .adult(adult)
                        .updatedAt(now)
                        .build());
        repository.save(flag);
    }

    @Override
    @Transactional
    public void deleteByTitleId(String titleId) {
        if (titleId == null || titleId.isBlank()) {
            return;
        }
        repository.deleteByTitleId(titleId);
    }
}
