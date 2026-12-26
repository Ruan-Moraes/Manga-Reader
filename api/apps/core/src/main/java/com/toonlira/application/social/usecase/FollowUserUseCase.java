package com.toonlira.application.social.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.toonlira.application.shared.event.UserFollowedEvent;
import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.application.shared.port.EventPublisherPort;
import com.toonlira.application.social.port.SocialGraphPort;
import com.toonlira.application.social.port.SocialGraphPort.ProfileSocial;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.entity.activity.FollowTargetType;
import com.toonlira.shared.constant.CacheNames;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Segue um usuário (DT-48). Idempotente (MERGE no grafo); o alvo precisa
 * existir e estar ativo no Postgres — o grafo cria os nós lazy.
 */
@Service
@RequiredArgsConstructor
public class FollowUserUseCase {
    private final SocialGraphPort socialGraph;
    private final UserRepositoryPort userRepository;
    private final EventPublisherPort eventPublisher;
    private final CacheInvalidationPort cacheInvalidation;

    public ProfileSocial execute(UUID followerId, UUID followeeId) {
        if (followerId.equals(followeeId)) {
            throw new BusinessRuleException("Não é possível seguir a si mesmo", 409);
        }

        User target = userRepository.findById(followeeId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", followeeId));

        if (target.isDeactivated()) {
            throw new ResourceNotFoundException("User", "id", followeeId);
        }

        boolean wasAlreadyFollowing = socialGraph.isFollowing(followerId, followeeId);

        socialGraph.follow(followerId, followeeId);
        cacheInvalidation.evictAfterCommit(CacheNames.USER_SOCIAL_COUNTS, followerId.toString());
        cacheInvalidation.evictAfterCommit(CacheNames.USER_SOCIAL_COUNTS, followeeId.toString());

        if (!wasAlreadyFollowing) {
            eventPublisher.publish("activity.user-followed", new UserFollowedEvent(
                    followerId.toString(), FollowTargetType.USER, followeeId.toString(),
                    target.getName(), target.getPhotoUrl()));
        }

        return socialGraph.getProfileSocial(followeeId, followerId);
    }
}
