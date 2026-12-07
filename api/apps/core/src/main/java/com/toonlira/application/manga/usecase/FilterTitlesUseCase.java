package com.toonlira.application.manga.usecase;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.toonlira.application.author.port.TitleAuthorRepositoryPort;
import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.manga.port.TitleRepositoryPort.TitleFilters;
import com.toonlira.application.manga.service.AdultContentAccessPolicy;
import com.toonlira.domain.category.valueobject.SortCriteria;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.shared.application.i18n.LocaleResolutionService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FilterTitlesUseCase {
    private final TitleRepositoryPort titleRepository;
    private final LocaleResolutionService localeResolutionService;
    private final TitleAuthorRepositoryPort titleAuthorRepository;
    private final AdultContentAccessPolicy adultContentAccessPolicy;

    public Page<Title> execute(List<String> genres, String status, Boolean adult, Long authorId,
                               SortCriteria sort, Pageable pageable, UUID userId, long randomSeed) {
        List<String> authorTitleIds = authorId == null ? null : titleAuthorRepository.findTitleIdsByAuthorId(authorId);
        if (authorTitleIds != null && authorTitleIds.isEmpty()) {
            return Page.empty(pageable);
        }

        Boolean effectiveAdult = adultContentAccessPolicy.mustExcludeAdult(userId) ? Boolean.FALSE : adult;
        List<Locale> locales = sort == SortCriteria.ALPHABETICAL
                ? localeResolutionService.currentContentLocales() : List.of();

        return titleRepository.findByFilters(
                new TitleFilters(genres, status, effectiveAdult, authorTitleIds), sort, randomSeed, locales, pageable);
    }
}
