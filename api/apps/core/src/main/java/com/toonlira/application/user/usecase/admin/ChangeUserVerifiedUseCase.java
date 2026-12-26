package com.toonlira.application.user.usecase.admin;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.user.entity.User;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Concede ou revoga o selo verificado de um usuário no painel administrativo (DT-48).
 */
@Service
@RequiredArgsConstructor
public class ChangeUserVerifiedUseCase {
    private final UserRepositoryPort userRepository;

    @Transactional
    public User execute(UUID targetUserId, boolean verified) {
        User user = userRepository.findByIdForUpdate(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", targetUserId));

        user.setVerified(verified);
        return userRepository.save(user);
    }
}
