package com.toonlira.infrastructure.persistence.postgres.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.toonlira.domain.event.entity.Event;
import com.toonlira.domain.event.valueobject.EventStatus;
import com.toonlira.domain.event.valueobject.EventType;

/**
 * Repositório JPA para eventos.
 * <p>
 * {@code organizer} é {@code @ManyToOne(LAZY)} e é mapeado tanto no detalhe quanto no
 * resumo (listagem). Como o mapeamento ocorre fora da transação do use case, os finders
 * usam {@code @EntityGraph} para carregá-lo junto (ManyToOne → seguro com paginação,
 * sem N+1 nem {@code LazyInitializationException}).
 */
public interface EventJpaRepository extends JpaRepository<Event, UUID> {
    @EntityGraph(attributePaths = "organizer")
    Optional<Event> findById(UUID id);

    @EntityGraph(attributePaths = "organizer")
    List<Event> findByIdIn(Collection<UUID> ids);

    @EntityGraph(attributePaths = "organizer")
    List<Event> findByTypeAndIdNotInOrderByStartDateDesc(EventType type, Collection<UUID> excludedIds, Pageable pageable);

    @EntityGraph(attributePaths = "organizer")
    List<Event> findByIdNotInOrderByStartDateDesc(Collection<UUID> excludedIds, Pageable pageable);

    @EntityGraph(attributePaths = "organizer")
    List<Event> findByStatus(EventStatus status);

    @EntityGraph(attributePaths = "organizer")
    List<Event> findAllByOrderByStartDateDesc();

    @EntityGraph(attributePaths = "organizer")
    Page<Event> findByStatus(EventStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "organizer")
    Page<Event> findAll(Pageable pageable);

    long countByStatus(EventStatus status);

    /**
     * Busca paginada no banco por substring em qualquer valor do JSONB
     * {@code title} (multilíngue). Native query Postgres ({@code jsonb_each_text}
     * + {@code ILIKE}) — não exercitada por testes H2/@DataJpaTest (H2 não
     * suporta JSONB; cobertura manual contra Postgres real). Substitui o
     * antigo carregamento de todos os eventos em memória.
     */
    @Query(value = """
            SELECT * FROM events e
            WHERE EXISTS (
                SELECT 1 FROM jsonb_each_text(e.title) kv
                WHERE kv.value ILIKE '%' || :q || '%')
            """,
            countQuery = """
            SELECT count(*) FROM events e
            WHERE EXISTS (
                SELECT 1 FROM jsonb_each_text(e.title) kv
                WHERE kv.value ILIKE '%' || :q || '%')
            """,
            nativeQuery = true)
    Page<Event> searchByTitle(@Param("q") String q, Pageable pageable);
}
