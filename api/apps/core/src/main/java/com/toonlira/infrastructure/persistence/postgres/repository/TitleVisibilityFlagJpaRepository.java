package com.toonlira.infrastructure.persistence.postgres.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.toonlira.infrastructure.persistence.postgres.entity.TitleVisibilityFlag;

public interface TitleVisibilityFlagJpaRepository extends JpaRepository<TitleVisibilityFlag, String> {
    @Modifying
    @Query("DELETE FROM TitleVisibilityFlag f WHERE f.titleId = :titleId")
    void deleteByTitleId(@Param("titleId") String titleId);
}
