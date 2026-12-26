package com.toonlira.application.group.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.group.port.GroupRepositoryPort;
import com.toonlira.domain.group.entity.Group;
import com.toonlira.domain.group.entity.GroupUser;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Busca os detalhes de um membro específico dentro de um grupo (DT-44).
 * Usa consulta direcionada para evitar carregar toda a lista de membros/apoiadores.
 */
@Service
@RequiredArgsConstructor
public class GetGroupMemberDetailUseCase {
    private final GroupRepositoryPort groupRepository;

    public record GroupMemberDetail(Group group, GroupUser membership) {
    }

    @Transactional(readOnly = true)
    public GroupMemberDetail execute(UUID groupId, UUID memberId) {
        GroupUser membership = groupRepository.findMemberByGroupIdAndMemberId(groupId, memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Membro do grupo", "id", memberId));

        return new GroupMemberDetail(membership.getGroup(), membership);
    }
}
