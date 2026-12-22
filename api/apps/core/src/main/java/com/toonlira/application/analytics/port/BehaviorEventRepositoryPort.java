package com.toonlira.application.analytics.port;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import com.toonlira.domain.analytics.entity.BehaviorEvent;

public interface BehaviorEventRepositoryPort {
    void insertIgnoringDuplicates(List<BehaviorEvent> events);

    void deleteAllByUserId(String userId);

    List<BehaviorEvent> findAllByUserId(String userId);

    Slice<BehaviorEvent> sliceByUserId(String userId, Pageable pageable);
}
