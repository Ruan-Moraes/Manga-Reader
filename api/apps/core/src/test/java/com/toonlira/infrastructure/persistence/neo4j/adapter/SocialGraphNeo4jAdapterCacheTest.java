package com.toonlira.infrastructure.persistence.neo4j.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.data.neo4j.core.Neo4jClient;

import com.toonlira.application.social.port.SocialGraphPort.ProfileSocial;
import com.toonlira.shared.constant.CacheNames;

@DisplayName("SocialGraphNeo4jAdapter — Cache de contadores sociais (DT-48)")
class SocialGraphNeo4jAdapterCacheTest {

    private Neo4jClient neo4jClient;
    private ConcurrentMapCacheManager cacheManager;
    private SocialGraphNeo4jAdapter adapter;

    @BeforeEach
    void setUp() {
        neo4jClient = mock(Neo4jClient.class, RETURNS_DEEP_STUBS);
        cacheManager = new ConcurrentMapCacheManager(CacheNames.USER_SOCIAL_COUNTS);
        adapter = new SocialGraphNeo4jAdapter(neo4jClient, cacheManager);
    }

    @Test
    @DisplayName("getProfileSocial deve cachear (followers, following) por alvo sem vazar followedByViewer entre visitantes")
    void deveCachearContagensIsolandoFollowedByViewer() {
        UUID targetId = UUID.randomUUID();
        UUID viewerA = UUID.randomUUID();
        UUID viewerB = UUID.randomUUID();

        var countSpec = mock(Neo4jClient.UnboundRunnableSpec.class, RETURNS_DEEP_STUBS);
        when(neo4jClient.query(contains("COUNT { (target)<-[:FOLLOWS]-() }"))).thenReturn(countSpec);
        when(countSpec.bindAll(anyMap()).fetchAs(ProfileSocial.class).mappedBy(any()).one())
                .thenReturn(Optional.of(new ProfileSocial(42, 7, true)));

        var existsSpec = mock(Neo4jClient.UnboundRunnableSpec.class, RETURNS_DEEP_STUBS);
        when(neo4jClient.query(contains("RETURN EXISTS"))).thenReturn(existsSpec);
        when(existsSpec.bindAll(anyMap()).fetchAs(Boolean.class).one())
                .thenReturn(Optional.of(false));

        ProfileSocial first = adapter.getProfileSocial(targetId, viewerA);
        assertThat(first).isEqualTo(new ProfileSocial(42, 7, true));

        ProfileSocial anon = adapter.getProfileSocial(targetId, null);
        assertThat(anon).isEqualTo(new ProfileSocial(42, 7, false));

        ProfileSocial secondViewer = adapter.getProfileSocial(targetId, viewerB);
        assertThat(secondViewer).isEqualTo(new ProfileSocial(42, 7, false));

        verify(neo4jClient, times(1)).query(contains("COUNT { (target)<-[:FOLLOWS]-() }"));
        verify(neo4jClient, times(1)).query(contains("RETURN EXISTS"));
    }

    @Test
    @DisplayName("follow deve invalidar as entradas de cache tanto do seguidor quanto do seguido")
    void deveInvalidarCacheNoFollow() {
        UUID follower = UUID.randomUUID();
        UUID followee = UUID.randomUUID();
        var cache = cacheManager.getCache(CacheNames.USER_SOCIAL_COUNTS);
        assertThat(cache).isNotNull();

        cache.put(follower.toString(), new SocialGraphNeo4jAdapter.SocialCounts(1, 5));
        cache.put(followee.toString(), new SocialGraphNeo4jAdapter.SocialCounts(10, 2));

        var writeSpec = mock(Neo4jClient.UnboundRunnableSpec.class, RETURNS_DEEP_STUBS);
        when(neo4jClient.query(anyString())).thenReturn(writeSpec);

        adapter.follow(follower, followee);

        assertThat(cache.get(follower.toString())).isNull();
        assertThat(cache.get(followee.toString())).isNull();
    }
}
