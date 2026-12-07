package com.toonlira.infrastructure.persistence.postgres.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;

import jakarta.persistence.LockModeType;

/**
 * Spring Data JPA Repository para Users.
 */
public interface UserJpaRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.email = :email")
    Optional<User> findByEmailForUpdate(@Param("email") String email);

    boolean existsByEmail(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByIdAndAccessTokenGenerationAndBannedFalseAndDeactivatedFalse(UUID id, UUID generation);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE users SET access_token_generation = :generation WHERE id = :userId", nativeQuery = true)
    void updateAccessTokenGeneration(@Param("userId") UUID userId, @Param("generation") UUID generation);

    Page<User> findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
            String name, String email, Pageable pageable);

    long countByRole(UserRole role);

    long countByBannedTrue();
}
