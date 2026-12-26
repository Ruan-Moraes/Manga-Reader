package com.toonlira.presentation.group.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * DTO enriquecido de membro de grupo retornado por {@code GET /api/groups/{id}/members/{memberId}} (DT-44).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GroupMemberDetailResponse(
        String id,
        String name,
        String username,
        String avatar,
        String bannerUrl,
        String bio,
        String role,
        String roleCode,
        String joinedAt,
        boolean verified,
        String groupId,
        String groupName,
        String groupUsername
) {
}
