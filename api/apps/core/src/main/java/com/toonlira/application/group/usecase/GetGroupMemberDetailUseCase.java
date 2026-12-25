package com.toonlira.application.group.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.group.port.GroupRepositoryPort;
import com.toonlira.domain.group.entity.Group;
import com.toonlira.domain.group.entity.GroupUser;
import com.toonlira.domain.group.valueobject.GroupUserType;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Busca os detalhes de um membro específico dentro de um grupo (DT-44).
 */
@Service
@RequiredArgsConstructor
public class GetGroupMemberDetailUseCase {
    private final GroupRepositoryPort groupRepository;

    public record GroupMemberDetail(Group group, GroupUser membership) {
    }

    @Transactional(readOnly = true)
    public GroupMemberDetail execute(UUID groupId, UUID memberId) {
        Group group = groupRepository.findByIdWithUsers(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo", "id", groupId));

        GroupUser membership = group.getGroupUsers().stream()
                .filter(gu -> gu.getType() == GroupUserType.MEMBER)
                .filter(gu -> matchesMember(gu, memberId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Membro do grupo", "id", memberId));

        return new GroupMemberDetail(group, membership);
    }

    private static boolean matchesMember(GroupUser gu, UUID memberId) {
        if (gu.getUser() != null && memberId.equals(gu.getUser().getId())) {
            return true;
        }
        return memberId.equals(gu.getId());
    }
}
