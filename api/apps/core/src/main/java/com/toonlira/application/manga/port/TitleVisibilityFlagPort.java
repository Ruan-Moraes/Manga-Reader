package com.toonlira.application.manga.port;

/**
 * Porta para manter a projeção BCNF {@code title_visibility_flags} no PostgreSQL (DT-72).
 */
public interface TitleVisibilityFlagPort {
    void upsert(String titleId, boolean adult);

    void deleteByTitleId(String titleId);
}
