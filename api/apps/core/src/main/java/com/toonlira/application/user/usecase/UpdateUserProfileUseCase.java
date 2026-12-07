package com.toonlira.application.user.usecase;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.shared.event.UserProfileUpdatedEvent;
import com.toonlira.application.shared.port.EventPublisherPort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.application.user.service.UsernameValidator;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.entity.UserSocialLink;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Atualiza o perfil do usuário autenticado.
 * <p>
 * Permite alterar: name, username (DT-48), bio, photoUrl, socialLinks.
 * Não permite alterar: email, role, passwordHash.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UpdateUserProfileUseCase {
    private final UserRepositoryPort userRepository;
    private final UsernameValidator usernameValidator;
    private final EventPublisherPort eventPublisher;

    public record UpdateProfileInput(
            UUID userId,
            String name,
            String username,
            String bio,
            String photoUrl,
            String bannerUrl,
            List<SocialLinkInput> socialLinks
    ) {}

    public record SocialLinkInput(String platform, String url) {}

    public User execute(UpdateProfileInput input) {
        User user = userRepository.findByIdForUpdate(input.userId())
                .filter(account -> !account.isDeactivated())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", input.userId()));

        if (input.name() != null) {
            user.setName(input.name());
        }

        if (input.username() != null) {
            String normalized = input.username().trim().toLowerCase();
            usernameValidator.validate(normalized);

            boolean changed = !normalized.equalsIgnoreCase(user.getUsername());
            if (changed && userRepository.existsByUsernameIgnoreCase(normalized)) {
                throw new BusinessRuleException("Username já está em uso: " + normalized, 409);
            }

            user.setUsername(normalized);
        }

        if (input.bio() != null) {
            user.setBio(input.bio());
        }

        if (input.photoUrl() != null) {
            user.setPhotoUrl(input.photoUrl());
        }

        if (input.bannerUrl() != null) {
            user.setBannerUrl(input.bannerUrl());
        }

        if (input.socialLinks() != null) {
            // orphanRemoval cuida de deletar os links antigos
            user.getSocialLinks().clear();

            for (SocialLinkInput linkInput : input.socialLinks()) {
                UserSocialLink link = UserSocialLink.builder()
                        .user(user)
                        .platform(linkInput.platform())
                        .url(linkInput.url())
                        .build();
                user.getSocialLinks().add(link);
            }
        }

        User saved = userRepository.save(user);

        eventPublisher.publish("user.profile.updated",
                new UserProfileUpdatedEvent(
                        saved.getId().toString(),
                        saved.getName(),
                        saved.getPhotoUrl()));

        return saved;
    }
}
