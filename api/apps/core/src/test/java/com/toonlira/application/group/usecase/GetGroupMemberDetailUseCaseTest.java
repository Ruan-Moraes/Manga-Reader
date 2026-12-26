package com.toonlira.application.group.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.group.port.GroupRepositoryPort;
import com.toonlira.domain.group.entity.Group;
import com.toonlira.domain.group.entity.GroupUser;
import com.toonlira.domain.group.valueobject.GroupRole;
import com.toonlira.domain.group.valueobject.GroupUserType;
import com.toonlira.domain.user.entity.User;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetGroupMemberDetailUseCase")
class GetGroupMemberDetailUseCaseTest {

    @Mock
    private GroupRepositoryPort groupRepository;

    @InjectMocks
    private GetGroupMemberDetailUseCase useCase;

    @Test
    @DisplayName("Retorna o membro efetivo do grupo e ignora apoiadores (SUPPORTER)")
    void returnsMemberAndIgnoresSupporters() {
        UUID groupId = UUID.randomUUID();
        UUID memberUserId = UUID.randomUUID();
        UUID supporterUserId = UUID.randomUUID();

        User memberUser = User.builder().id(memberUserId).name("Revisor").build();
        User supporterUser = User.builder().id(supporterUserId).name("Apoiador").build();

        Group group = Group.builder()
                .id(groupId)
                .name(LocalizedString.ofDefault("Scan"))
                .username("scan")
                .build();

        GroupUser member = GroupUser.builder()
                .group(group)
                .user(memberUser)
                .type(GroupUserType.MEMBER)
                .role(GroupRole.REVISOR)
                .build();

        when(groupRepository.findMemberByGroupIdAndMemberId(groupId, memberUserId)).thenReturn(Optional.of(member));
        when(groupRepository.findMemberByGroupIdAndMemberId(groupId, supporterUserId)).thenReturn(Optional.empty());

        var detail = useCase.execute(groupId, memberUserId);
        assertThat(detail.membership().getUser().getName()).isEqualTo("Revisor");
        assertThat(detail.group().getId()).isEqualTo(groupId);

        assertThatThrownBy(() -> useCase.execute(groupId, supporterUserId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
