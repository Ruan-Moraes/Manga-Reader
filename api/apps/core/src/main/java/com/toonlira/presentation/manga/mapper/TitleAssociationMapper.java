package com.toonlira.presentation.manga.mapper;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import com.toonlira.domain.author.entity.TitleAuthor;
import com.toonlira.domain.author.valueobject.AuthorRole;
import com.toonlira.domain.publisher.entity.TitlePublisher;
import com.toonlira.presentation.manga.dto.TitleAuthorResponse;
import com.toonlira.presentation.manga.dto.TitlePublisherResponse;

/**
 * Converte junções canônicas {@code title_authors} / {@code title_publishers} em DTOs
 * e strings derivadas de exibição (DT-52).
 */
public final class TitleAssociationMapper {

    private TitleAssociationMapper() {
    }

    public static List<TitleAuthorResponse> toAuthorResponses(List<TitleAuthor> links) {
        if (links == null) return List.of();

        return links.stream()
                .map(link -> new TitleAuthorResponse(
                        link.getAuthor().getId(),
                        link.getAuthor().getName(),
                        link.getAuthor().getSlug(),
                        link.getRole().name()))
                .toList();
    }

    public static List<TitlePublisherResponse> toPublisherResponses(List<TitlePublisher> links) {
        if (links == null) return List.of();

        return links.stream()
                .map(link -> new TitlePublisherResponse(
                        link.getPublisher().getId(),
                        link.getPublisher().getName(),
                        link.getPublisher().getSlug()))
                .toList();
    }

    public static String formatAuthorsByRole(List<TitleAuthor> links, AuthorRole role) {
        if (links == null || links.isEmpty()) return null;

        String joined = links.stream()
                .filter(link -> link != null && link.getRole() == role && link.getAuthor() != null)
                .map(link -> link.getAuthor().getName())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }

    public static String formatPublishers(List<TitlePublisher> links) {
        if (links == null || links.isEmpty()) return null;

        String joined = links.stream()
                .filter(link -> link != null && link.getPublisher() != null)
                .map(link -> link.getPublisher().getName())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }
}
