package com.toonlira.application.news.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.news.port.NewsRepositoryPort;
import com.toonlira.domain.news.entity.NewsItem;
import com.toonlira.domain.news.valueobject.NewsStatus;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeNewsStatusUseCase")
class ChangeNewsStatusUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    @Mock
    private NewsRepositoryPort repository;

    private ChangeNewsStatusUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ChangeNewsStatusUseCase(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Publica, agenda, move para rascunho e despublica notícia existente")
    void transitionsThroughNewsLifecycle() {
        NewsItem news = NewsItem.builder().id("n-1").status(NewsStatus.DRAFT).build();
        when(repository.findById("n-1")).thenReturn(Optional.of(news));
        when(repository.save(any(NewsItem.class))).thenAnswer(inv -> inv.getArgument(0));

        NewsItem published = useCase.publish("n-1");
        assertThat(published.getStatus()).isEqualTo(NewsStatus.PUBLISHED);

        NewsItem unpublished = useCase.unpublish("n-1");
        assertThat(unpublished.getStatus()).isEqualTo(NewsStatus.UNPUBLISHED);

        NewsItem draft = useCase.moveToDraft("n-1");
        assertThat(draft.getStatus()).isEqualTo(NewsStatus.DRAFT);

        Instant future = NOW.plusSeconds(3600);
        NewsItem scheduled = useCase.schedule("n-1", future);
        assertThat(scheduled.getStatus()).isEqualTo(NewsStatus.SCHEDULED);
        assertThat(scheduled.getScheduledAt()).isEqualTo(future);

        verify(repository, times(4)).save(news);
    }

    @Test
    @DisplayName("Lança 404 quando notícia não existe")
    void throwsWhenNewsNotFound() {
        when(repository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.publish("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
