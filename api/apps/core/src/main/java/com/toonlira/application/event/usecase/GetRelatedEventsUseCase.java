package com.toonlira.application.event.usecase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.event.port.EventRepositoryPort;
import com.toonlira.domain.event.entity.Event;
import com.toonlira.domain.event.valueobject.EventStatus;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Busca eventos relacionados a um evento específico (DT-44).
 * <p>
 * Prioriza:
 * <ol>
 *   <li>{@code relatedEventIds} explicitamente associados ao evento;</li>
 *   <li>eventos ativos/próximos do mesmo {@code EventType};</li>
 *   <li>fallback para os eventos mais recentes da plataforma.</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class GetRelatedEventsUseCase {
    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 12;

    private final EventRepositoryPort eventRepository;

    @Transactional(readOnly = true)
    public List<Event> execute(UUID eventId, int requestedLimit) {
        int limit = Math.clamp(requestedLimit, MIN_LIMIT, MAX_LIMIT);

        Event target = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Evento", "id", eventId));

        Set<UUID> excluded = new LinkedHashSet<>();
        excluded.add(eventId);

        List<Event> related = new ArrayList<>(limit);

        List<UUID> explicitIds = parseRelatedUuids(target.getRelatedEventIds(), excluded, limit);
        if (!explicitIds.isEmpty()) {
            Map<UUID, Event> byId = eventRepository.findByIds(explicitIds).stream()
                    .collect(Collectors.toMap(Event::getId, Function.identity()));
            for (UUID id : explicitIds) {
                Event match = byId.get(id);
                if (match != null && related.size() < limit) {
                    related.add(match);
                    excluded.add(id);
                }
            }
        }

        if (related.size() < limit && target.getType() != null) {
            int remaining = limit - related.size();
            List<Event> sameType = eventRepository.findRelatedByTypeExcluding(
                    target.getType(),
                    excluded,
                    remaining * 2
            );
            sameType.stream()
                    .sorted(Comparator.comparingInt(GetRelatedEventsUseCase::statusPriority))
                    .limit(remaining)
                    .forEach(event -> {
                        related.add(event);
                        excluded.add(event.getId());
                    });
        }

        if (related.size() < limit) {
            int remaining = limit - related.size();
            List<Event> recent = eventRepository.findRecentExcluding(excluded, remaining);
            related.addAll(recent);
        }

        return related;
    }

    private static int statusPriority(Event event) {
        if (event.getStatus() == null) {
            return 2;
        }
        return event.getStatus() == EventStatus.ENDED ? 1 : 0;
    }

    private static List<UUID> parseRelatedUuids(List<String> rawIds, Set<UUID> excluded, int limit) {
        if (rawIds == null || rawIds.isEmpty()) {
            return List.of();
        }
        List<UUID> parsed = new ArrayList<>();
        for (String raw : rawIds) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            try {
                UUID uuid = UUID.fromString(raw.trim());
                if (!excluded.contains(uuid) && !parsed.contains(uuid)) {
                    parsed.add(uuid);
                    if (parsed.size() >= limit) {
                        break;
                    }
                }
            } catch (IllegalArgumentException ignored) {
                // IDs legados não-UUID em jsonb são ignorados com segurança.
            }
        }
        return parsed;
    }
}
