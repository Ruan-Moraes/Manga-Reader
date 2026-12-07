package com.toonlira.application.user.port;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;

/**
 * Port de saída — acesso a dados de Users (PostgreSQL).
 */
public interface UserRepositoryPort {
    Optional<User> findById(UUID id);

    /** Carrega e bloqueia a conta até o fim da transação que altera suas sessões. */
    Optional<User> findByIdForUpdate(UUID id);

    Optional<User> findByEmailForUpdate(String email);

    /** Busca em lote — resolve autores de uma página de UGC numa única query (sem N+1). */
    List<User> findAllById(Collection<UUID> ids);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** DT-48: checagem de disponibilidade do handle (case-insensitive). */
    boolean existsByUsernameIgnoreCase(String username);

    User save(User user);

    boolean acceptsAccessToken(UUID userId, UUID generation);

    void revokeAccessTokens(UUID userId);

    void deleteById(UUID id);

    Page<User> findAll(Pageable pageable);

    Page<User> searchByNameOrEmail(String query, Pageable pageable);

    long count();

    long countByRole(UserRole role);

    long countByBannedTrue();
}
