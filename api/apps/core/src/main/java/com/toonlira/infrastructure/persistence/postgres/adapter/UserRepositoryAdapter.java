package com.toonlira.infrastructure.persistence.postgres.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;
import com.toonlira.infrastructure.persistence.postgres.repository.UserJpaRepository;

import lombok.RequiredArgsConstructor;

/**
 * Adapter que conecta o port {@link UserRepositoryPort} ao Spring Data JPA.
 */
@Component
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepositoryPort {
    private final UserJpaRepository jpaRepository;

    @Override
    public Optional<User> findById(UUID id) {
        return jpaRepository.findById(id);
    }

    @Override
    public Optional<User> findByIdForUpdate(UUID id) {
        return jpaRepository.findByIdForUpdate(id);
    }

    @Override
    public Optional<User> findByEmailForUpdate(String email) {
        return jpaRepository.findByEmailForUpdate(email);
    }

    @Override
    public List<User> findAllById(Collection<UUID> ids) {
        return jpaRepository.findAllById(ids);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return jpaRepository.findByEmail(email);
    }

    @Override
    public boolean existsByEmail(String email) {
        return jpaRepository.existsByEmail(email);
    }

    @Override
    public boolean existsByUsernameIgnoreCase(String username) {
        return jpaRepository.existsByUsernameIgnoreCase(username);
    }

    @Override
    public User save(User user) {
        return jpaRepository.save(user);
    }

    @Override
    public boolean acceptsAccessToken(UUID userId, UUID generation) {
        return jpaRepository.existsByIdAndAccessTokenGenerationAndBannedFalseAndDeactivatedFalse(userId, generation);
    }

    @Override
    public void revokeAccessTokens(UUID userId) {
        jpaRepository.updateAccessTokenGeneration(userId, UUID.randomUUID());
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
    }

    @Override
    public Page<User> findAll(Pageable pageable) {
        return jpaRepository.findAll(pageable);
    }

    @Override
    public Page<User> searchByNameOrEmail(String query, Pageable pageable) {
        return jpaRepository.findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                query, query, pageable);
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    @Override
    public long countByRole(UserRole role) {
        return jpaRepository.countByRole(role);
    }

    @Override
    public long countByBannedTrue() {
        return jpaRepository.countByBannedTrue();
    }
}
