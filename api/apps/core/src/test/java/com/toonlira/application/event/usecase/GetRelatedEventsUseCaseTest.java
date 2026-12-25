package com.toonlira.application.event.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.event.port.EventRepositoryPort;
import com.toonlira.domain.event.entity.Event;
import com.toonlira.domain.event.valueobject.EventStatus;
import com.toonlira.domain.event.valueobject.EventTimeline;
import com.toonlira.domain.event.valueobject.EventType;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetRelatedEventsUseCase")
class GetRelatedEventsUseCaseTest {

    @Mock
    private EventRepositoryPort eventRepository;

    @InjectMocks
    private GetRelatedEventsUseCase useCase;

    private static Event event(UUID id, String title, EventType type, EventStatus status, List<String> relatedIds) {
        return Event.builder()
                .id(id)
                .title(LocalizedString.ofDefault(title))
                .type(type)
                .status(status)
                .timeline(EventTimeline.UPCOMING)
                .startDate(LocalDateTime.of(2026, 8, 1, 10, 0))
                .endDate(LocalDateTime.of(2026, 8, 2, 20, 0))
                .relatedEventIds(relatedIds)
                .build();
    }

    @Test
    @DisplayName("Prioriza relatedEventIds explícitos, complementa pelo mesmo tipo (ativos primeiro) e fallback recente")
    void prioritizesExplicitThenSameTypeThenRecent() {
        UUID targetId = UUID.randomUUID();
        UUID explicitId = UUID.randomUUID();
        UUID sameTypeActiveId = UUID.randomUUID();
        UUID sameTypeEndedId = UUID.randomUUID();
        UUID recentFallbackId = UUID.randomUUID();

        Event target = event(targetId, "CCXP", EventType.CONVENCAO, EventStatus.HAPPENING_NOW, List.of(explicitId.toString(), "invalid-id"));
        Event explicit = event(explicitId, "Anime Friends", EventType.CONVENCAO, EventStatus.COMING_SOON, List.of());
        Event sameTypeEnded = event(sameTypeEndedId, "Old Expo", EventType.CONVENCAO, EventStatus.ENDED, List.of());
        Event sameTypeActive = event(sameTypeActiveId, "Active Expo", EventType.CONVENCAO, EventStatus.REGISTRATIONS_OPEN, List.of());
        Event fallback = event(recentFallbackId, "Live Mangá", EventType.LIVE, EventStatus.COMING_SOON, List.of());

        when(eventRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(eventRepository.findByIds(List.of(explicitId))).thenReturn(List.of(explicit));
        when(eventRepository.findRelatedByTypeExcluding(eq(EventType.CONVENCAO), any(), anyInt()))
                .thenReturn(List.of(sameTypeEnded, sameTypeActive));
        when(eventRepository.findRecentExcluding(any(), eq(1)))
                .thenReturn(List.of(fallback));

        List<Event> result = useCase.execute(targetId, 4);

        assertThat(result).extracting(Event::getId)
                .containsExactly(explicitId, sameTypeActiveId, sameTypeEndedId, recentFallbackId);
    }

    @Test
    @DisplayName("Lança 404 quando o evento alvo não existe")
    void throws404WhenTargetMissing() {
        UUID missing = UUID.randomUUID();
        when(eventRepository.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(missing, 4))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
