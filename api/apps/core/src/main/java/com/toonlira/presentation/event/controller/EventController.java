package com.toonlira.presentation.event.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.toonlira.application.event.usecase.GetEventByIdUseCase;
import com.toonlira.application.event.usecase.GetEventsByStatusUseCase;
import com.toonlira.application.event.usecase.GetEventsUseCase;
import com.toonlira.application.event.usecase.GetRelatedEventsUseCase;
import com.toonlira.domain.event.valueobject.EventStatus;
import com.toonlira.presentation.event.dto.EventResponse;
import com.toonlira.presentation.event.dto.EventSummaryResponse;
import com.toonlira.presentation.event.mapper.EventMapper;
import com.toonlira.shared.dto.ApiResponse;
import com.toonlira.shared.dto.PageResponse;
import com.toonlira.shared.web.PageParams;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Controller de eventos — totalmente público.
 */
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@Tag(name = "Events", description = "Eventos da comunidade")
public class EventController {
    private final GetEventsUseCase getEventsUseCase;
    private final GetEventByIdUseCase getEventByIdUseCase;
    private final GetEventsByStatusUseCase getEventsByStatusUseCase;
    private final GetRelatedEventsUseCase getRelatedEventsUseCase;
    private final EventMapper eventMapper;

    @GetMapping
    @Operation(summary = "Listar eventos", description = "Retorna eventos com paginação")
    public ResponseEntity<ApiResponse<PageResponse<EventSummaryResponse>>> getAll(
            @PageParams(defaultSort = "startDate", defaultDirection = "desc")
            Pageable pageable
    ) {
        var result = getEventsUseCase.execute(pageable);

        var mapped = result.map(eventMapper::toSummary);

        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(mapped)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar evento por ID")
    public ResponseEntity<ApiResponse<EventResponse>> getById(@PathVariable UUID id) {
        var event = getEventByIdUseCase.execute(id);

        return ResponseEntity.ok(ApiResponse.success(eventMapper.toResponse(event)));
    }

    @GetMapping("/{id}/related")
    @Operation(summary = "Listar eventos relacionados", description = "Retorna até 12 eventos relacionados por vínculo explícito, tipo ou recência")
    public ResponseEntity<ApiResponse<List<EventSummaryResponse>>> getRelated(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "4") int size
    ) {
        var related = getRelatedEventsUseCase.execute(id, size).stream()
                .map(eventMapper::toSummary)
                .toList();

        return ResponseEntity.ok(ApiResponse.success(related));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Filtrar eventos por status")
    public ResponseEntity<ApiResponse<PageResponse<EventSummaryResponse>>> getByStatus(
            @PathVariable String status,
            @PageParams(defaultSort = "startDate", defaultDirection = "desc",
                    ignoreRequestSort = true)
            Pageable pageable
    ) {
        var eventStatus = EventStatus.fromValue(status);

        var result = getEventsByStatusUseCase.execute(eventStatus, pageable);

        var mapped = result.map(eventMapper::toSummary);

        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(mapped)));
    }
}
