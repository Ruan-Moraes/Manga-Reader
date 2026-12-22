package com.toonlira.infrastructure.persistence.postgres.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Projeção mínima BCNF ({@code title_id -> adult}) sincronizada com o catálogo
 * MongoDB para paginação SQL da biblioteca sob política de conteúdo adulto (DT-72).
 */
@Entity
@Table(name = "title_visibility_flags")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TitleVisibilityFlag {
    @Id
    @Column(name = "title_id", length = 64, nullable = false)
    private String titleId;

    @Column(nullable = false)
    private boolean adult;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
