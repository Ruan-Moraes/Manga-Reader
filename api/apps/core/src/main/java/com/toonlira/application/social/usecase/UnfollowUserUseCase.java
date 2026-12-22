package com.toonlira.application.social.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.toonlira.application.shared.port.CacheInvalidationPort;
import com.toonlira.application.social.port.SocialGraphPort;
import com.toonlira.application.social.port.SocialGraphPort.ProfileSocial;
import com.toonlira.shared.constant.CacheNames;

import lombok.RequiredArgsConstructor;

/**
 * Deixa de seguir um usuário (DT-48). Idempotente — remover uma aresta
 * inexistente é no-op (não valida existência do alvo: o unfollow deve
 * funcionar mesmo para contas já removidas).
 */
@Service
@RequiredArgsConstructor
public class UnfollowUserUseCase {
    private final SocialGraphPort socialGraph;
    private final CacheInvalidationPort cacheInvalidation;

    public ProfileSocial execute(UUID followerId, UUID followeeId) {
        socialGraph.unfollow(followerId, followeeId);
        cacheInvalidation.evictAfterCommit(CacheNames.USER_SOCIAL_COUNTS, followerId.toString());
        cacheInvalidation.evictAfterCommit(CacheNames.USER_SOCIAL_COUNTS, followeeId.toString());

        return socialGraph.getProfileSocial(followeeId, followerId);
    }
}
