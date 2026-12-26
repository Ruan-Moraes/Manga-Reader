package com.toonlira.infrastructure.persistence.postgres.adapter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.toonlira.application.group.port.GroupRepositoryPort;
import com.toonlira.application.group.port.GroupWorkReference;
import com.toonlira.domain.group.entity.Group;
import com.toonlira.domain.group.entity.GroupUser;
import com.toonlira.infrastructure.persistence.postgres.repository.GroupJpaRepository;
import com.toonlira.application.manga.port.TitleReferenceMatch;
import com.toonlira.domain.manga.valueobject.TitleSearchMatchType;

import lombok.RequiredArgsConstructor;

/**
 * Adapter que conecta o port de Group ao Spring Data JPA.
 */
@Component
@RequiredArgsConstructor
public class GroupRepositoryAdapter implements GroupRepositoryPort {
    private final GroupJpaRepository repository;

    @Override
    public List<Group> findAll() {
        return repository.findAll();
    }

    @Override
    public Optional<Group> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public Optional<Group> findByUsername(String username) {
        return repository.findByUsername(username);
    }

    @Override
    public Optional<Group> findByIdWithUsers(UUID id) {
        return repository.findByIdWithUsers(id);
    }

    @Override
    public Optional<Group> findByUsernameWithUsers(String username) {
        return repository.findByUsernameWithUsers(username);
    }

    @Override
    public Page<Group> findAllWithUsers(Pageable pageable) {
        Page<UUID> idsPage = repository.findAllIds(pageable);

        if (idsPage.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        List<Group> groups = repository.findAllWithUsersByIds(idsPage.getContent());

        return new PageImpl<>(groups, pageable, idsPage.getTotalElements());
    }

    @Override
    public boolean existsByUsername(String username) {
        return repository.existsByUsername(username);
    }

    @Override
    public Group save(Group group) {
        return repository.save(group);
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }

    @Override
    public List<Group> findByTitleId(String titleId) {
        return repository.findByTitleId(titleId);
    }

    @Override
    public Page<Group> findByTitleId(String titleId, Pageable pageable) {
        return repository.findByTitleId(titleId, pageable);
    }

    @Override
    public void deleteWorksByTitleId(String titleId) {
        List<UUID> affected = repository.findGroupIdsByWorkTitleId(titleId);

        if (repository.deleteWorksByTitleId(titleId) > 0 && !affected.isEmpty()) {
            repository.reconcileTotalTitlesForIds(affected);
        }
    }

    @Override
    public List<Group> findGroupsByMemberUserId(UUID userId) {
        return repository.findGroupsByMemberUserId(userId);
    }

    @Override
    public List<Group> findGroupsBySupporterUserId(UUID userId) {
        return repository.findGroupsBySupporterUserId(userId);
    }

    @Override
    public List<Group> findAvailableGroupsForUser(UUID userId) {
        return repository.findAvailableGroupsForUser(userId);
    }

    @Override
    public Page<Group> findAll(Pageable pageable) {
        return repository.findAll(pageable);
    }

    @Override
    public Page<Group> searchByName(String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        var lower = query.toLowerCase();

        var matches = repository.findAll().stream()
                .filter(g -> matchesAnyLocale(g, lower))
                .toList();

        int from = (int) Math.min(pageable.getOffset(), matches.size());

        int to = Math.min(from + pageable.getPageSize(), matches.size());

        return new PageImpl<>(matches.subList(from, to), pageable, matches.size());
    }

    @Override
    public Page<Group> searchCatalog(String normalizedQuery, Pageable pageable) {
        return repository.searchCatalog(normalizedQuery, pageable);
    }

    @Override
    public List<GroupWorkReference> findWorkTitleIdsByGroupIds(List<UUID> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();

        return repository.findWorkTitleIdsByGroupIds(groupIds).stream()
                .map(reference -> new GroupWorkReference(
                        reference.getGroupId(), reference.getTitleId()))
                .toList();
    }

    @Override
    public List<TitleReferenceMatch> searchTitleReferences(String query) {
        if (query == null || query.isBlank()) return List.of();

        return repository.searchTitleReferences(query).stream()
                .map(match -> new TitleReferenceMatch(
                        match.getTitleId(),
                        TitleSearchMatchType.GROUP,
                        match.getMatchedText()))
                .toList();
    }

    private static boolean matchesAnyLocale(Group g, String lowerQuery) {
        if (g.getName() == null) return false;

        return g.getName().values().values().stream()
                .anyMatch(v -> v != null && v.toLowerCase().contains(lowerQuery));
    }

    @Override
    public long count() {
        return repository.count();
    }

    @Override
    public boolean existsActiveMemberByUserId(UUID userId) {
        return repository.existsActiveMemberByUserId(userId);
    }

    @Override
    public Optional<GroupUser> findMemberByGroupIdAndMemberId(UUID groupId, UUID memberId) {
        return repository.findMemberByGroupIdAndMemberId(groupId, memberId);
    }
}
