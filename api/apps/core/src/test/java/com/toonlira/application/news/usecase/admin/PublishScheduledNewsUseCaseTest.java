package com.toonlira.application.news.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.news.port.NewsRepositoryPort;
import com.toonlira.domain.news.entity.NewsItem;
import com.toonlira.domain.news.valueobject.NewsStatus;

@ExtendWith(MockitoExtension.class)
@DisplayName("PublishScheduledNewsUseCase")
class PublishScheduledNewsUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    @Mock
    private NewsRepositoryPort repository;

    private PublishScheduledNewsUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new PublishScheduledNewsUseCase(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Publica em lote todas as notícias agendadas vencidas")
    void publishesDueScheduledNews() {
        NewsItem n1 = NewsItem.builder().id("n-1").status(NewsStatus.SCHEDULED).scheduledAt(NOW.minusSeconds(60)).build();
        NewsItem n2 = NewsItem.builder().id("n-2").status(NewsStatus.SCHEDULED).scheduledAt(NOW.minusSeconds(10)).build();
        List<NewsItem> due = List.of(n1, n2);
        when(repository.findScheduledBefore(NOW)).thenReturn(due);

        int count = useCase.execute();

        assertThat(count).isEqualTo(2);
        assertThat(n1.getStatus()).isEqualTo(NewsStatus.PUBLISHED);
        assertThat(n2.getStatus()).isEqualTo(NewsStatus.PUBLISHED);
        verify(repository).saveAll(due);
    }

    @Test
    @DisplayName("Retorna zero quando não há notícias agendadas vencidas")
    void returnsZeroWhenNothingDue() {
        when(repository.findScheduledBefore(NOW)).thenReturn(List.of());

        int count = useCase.execute();

        assertThat(count).isZero();
        verify(repository).saveAll(List.of());
    }
}
