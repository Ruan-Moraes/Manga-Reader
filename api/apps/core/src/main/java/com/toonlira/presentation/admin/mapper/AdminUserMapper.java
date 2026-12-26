package com.toonlira.presentation.admin.mapper;

import com.toonlira.domain.user.entity.User;
import com.toonlira.presentation.admin.dto.AdminUserResponse;

/**
 * Mapper estático User → AdminUserResponse.
 */
public final class AdminUserMapper {

    private AdminUserMapper() {
    }

    public static AdminUserResponse toResponse(User user) {
        return new AdminUserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhotoUrl(),
                user.getRole().name(),
                user.isVerified(),
                user.isBanned(),
                user.getBannedAt(),
                user.getBannedReason(),
                user.getBannedUntil(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
