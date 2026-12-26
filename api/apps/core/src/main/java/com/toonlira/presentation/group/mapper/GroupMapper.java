package com.toonlira.presentation.group.mapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import com.toonlira.application.label.service.DomainLabelService;
import com.toonlira.domain.group.entity.Group;
import com.toonlira.domain.group.entity.GroupUser;
import com.toonlira.domain.group.entity.GroupWork;
import com.toonlira.domain.group.valueobject.GroupRole;
import com.toonlira.domain.group.valueobject.GroupUserType;
import com.toonlira.presentation.group.dto.GroupMemberDetailResponse;
import com.toonlira.presentation.group.dto.GroupMemberResponse;
import com.toonlira.presentation.group.dto.GroupPreviewResponse;
import com.toonlira.presentation.group.dto.GroupResponse;
import com.toonlira.presentation.group.dto.GroupSupporterResponse;
import com.toonlira.presentation.group.dto.GroupWorkResponse;
import com.toonlira.presentation.shared.mapper.LocalizedMappingHelper;

import lombok.RequiredArgsConstructor;

/**
 * Mapper Group → DTOs públicos. Resolve {@code name} e {@code description}
 * pelo locale do request via {@link LocaleResolutionService}.
 */
@Component
@RequiredArgsConstructor
public class GroupMapper {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final String GROUP_ROLE_LABEL_TYPE = "group_role";

    private final LocalizedMappingHelper i18n;
    private final ObjectProvider<DomainLabelService> domainLabelServiceProvider;

    public GroupResponse toResponse(Group group) {
        if (group == null) return null;

        var groupUsers = group.getGroupUsers();
        var members = filterByType(groupUsers, GroupUserType.MEMBER);
        var supporters = filterByType(groupUsers, GroupUserType.SUPPORTER);

        return new GroupResponse(
                group.getId().toString(),
                i18n.toResolvedString(group.getName()),
                group.getUsername(),
                group.getLogo(),
                group.getBanner(),
                i18n.toResolvedString(group.getDescription()),
                group.getWebsite(),
                group.getTotalTitles(),
                group.getFoundedYear(),
                formatDate(group.getPlatformJoinedAt()),
                group.getStatus().name().toLowerCase(),
                mapMembers(members),
                mapSupporters(supporters),
                group.getGenres(),
                group.getFocusTags(),
                group.getRating(),
                group.getPopularity(),
                mapWorks(group.getTranslatedWorks())
        );
    }

    public GroupPreviewResponse toPreviewResponse(Group group) {
        if (group == null) return null;

        return new GroupPreviewResponse(
                group.getId() == null ? null : group.getId().toString(),
                i18n.toResolvedString(group.getName()),
                group.getUsername(),
                group.getLogo(),
                group.getBanner(),
                i18n.toResolvedString(group.getDescription()),
                group.getWebsite(),
                group.getTotalTitles(),
                group.getFoundedYear(),
                formatDate(group.getPlatformJoinedAt()),
                group.getStatus() == null ? null : group.getStatus().name().toLowerCase(),
                group.getGenres(),
                group.getFocusTags(),
                group.getRating(),
                group.getPopularity()
        );
    }

    public GroupMemberDetailResponse toMemberDetailResponse(Group group, GroupUser membership) {
        if (group == null || membership == null || membership.getUser() == null) {
            return null;
        }
        var user = membership.getUser();
        return new GroupMemberDetailResponse(
                user.getId().toString(),
                user.getName(),
                user.getUsername(),
                user.getPhotoUrl(),
                user.getBannerUrl(),
                user.getBio(),
                resolveGroupRoleLabel(membership.getRole()),
                membership.getRole() != null ? membership.getRole().name() : null,
                formatDate(membership.getJoinedAt()),
                user.isVerified(),
                group.getId().toString(),
                i18n.toResolvedString(group.getName()),
                group.getUsername()
        );
    }

    private String resolveGroupRoleLabel(GroupRole role) {
        if (role == null) return null;
        DomainLabelService labels = domainLabelServiceProvider.getIfAvailable();
        if (labels == null) {
            return role.getDisplayName();
        }
        return labels.resolveLabel(GROUP_ROLE_LABEL_TYPE, role.name(), role.getDisplayName());
    }

    private static List<GroupUser> filterByType(List<GroupUser> groupUsers, GroupUserType type) {
        if (groupUsers == null) return Collections.emptyList();

        return groupUsers.stream()
                .filter(gu -> gu.getType() == type)
                .toList();
    }

    private static List<GroupMemberResponse> mapMembers(List<GroupUser> members) {
        if (members == null || members.isEmpty()) return Collections.emptyList();

        return members.stream()
                .map(m -> new GroupMemberResponse(
                        m.getUser().getId().toString(),
                        m.getUser().getName(),
                        m.getUser().getPhotoUrl(),
                        m.getUser().getBio(),
                        m.getRole() != null ? m.getRole().getDisplayName() : null,
                        formatDate(m.getJoinedAt())
                ))
                .toList();
    }

    private static List<GroupSupporterResponse> mapSupporters(List<GroupUser> supporters) {
        if (supporters == null || supporters.isEmpty()) return Collections.emptyList();

        return supporters.stream()
                .map(s -> new GroupSupporterResponse(
                        s.getUser().getId().toString(),
                        s.getUser().getName(),
                        s.getUser().getPhotoUrl(),
                        formatDate(s.getJoinedAt())
                ))
                .toList();
    }

    private static List<GroupWorkResponse> mapWorks(List<GroupWork> works) {
        if (works == null) return Collections.emptyList();

        return works.stream()
                .map(w -> new GroupWorkResponse(
                        w.getTitleId(),
                        w.getTitle(),
                        w.getCover(),
                        w.getChapters(),
                        w.getStatus().name().toLowerCase(),
                        w.getPopularity(),
                        formatDate(w.getUpdatedAt()),
                        w.getGenres()
                ))
                .toList();
    }

    private static String formatDate(LocalDateTime dateTime) {
        if (dateTime == null) return null;

        return dateTime.format(FMT);
    }
}
