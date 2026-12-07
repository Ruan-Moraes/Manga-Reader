package com.toonlira.application.manga.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.toonlira.application.author.port.TitleAuthorRepositoryPort;
import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.manga.port.TitleRepositoryPort.TitleFilters;
import com.toonlira.application.manga.service.AdultContentAccessPolicy;
import com.toonlira.domain.category.valueobject.SortCriteria;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.shared.application.i18n.LocaleResolutionService;

@ExtendWith(MockitoExtension.class)
class FilterTitlesUseCaseTest {
    @Mock
    private TitleRepositoryPort titleRepository;
    @Mock
    private LocaleResolutionService localeResolutionService;
    @Mock
    private TitleAuthorRepositoryPort titleAuthorRepository;
    @Mock
    private AdultContentAccessPolicy adultContentAccessPolicy;

    @InjectMocks
    private FilterTitlesUseCase useCase;

    private final PageRequest page = PageRequest.of(1, 10);

    @Test
    void resolvesContentLanguagesOnceAndPassesPageAndSafeFilters() {
        var userId = UUID.randomUUID();
        var genres = List.of("Ação", "Aventura");
        var titleIds = List.of("1", "3");
        var locales = List.of(Locale.US, Locale.forLanguageTag("pt-BR"));
        var filters = new TitleFilters(genres, "ONGOING", false, titleIds);
        var result = Page.<Title>empty(page);
        when(adultContentAccessPolicy.mustExcludeAdult(userId)).thenReturn(true);
        when(titleAuthorRepository.findTitleIdsByAuthorId(7L)).thenReturn(titleIds);
        when(localeResolutionService.currentContentLocales()).thenReturn(locales);
        when(titleRepository.findByFilters(filters, SortCriteria.ALPHABETICAL, 0, locales, page)).thenReturn(result);

        assertThat(useCase.execute(genres, "ONGOING", true, 7L, SortCriteria.ALPHABETICAL, page, userId, 0))
                .isSameAs(result);
        verify(localeResolutionService).currentContentLocales();
    }

    @Test
    void skipsLocaleLookupForOtherSortsAndForwardsSeed() {
        var filters = new TitleFilters(List.of(), "ALL", true, null);
        var result = Page.<Title>empty(page);
        when(titleRepository.findByFilters(filters, SortCriteria.RANDOM, 42, List.of(), page)).thenReturn(result);

        assertThat(useCase.execute(List.of(), "ALL", true, null, SortCriteria.RANDOM, page, null, 42))
                .isSameAs(result);
        verifyNoInteractions(localeResolutionService);
    }

    @Test
    void returnsEmptyPageWithoutQueryingMongoWhenAuthorHasNoTitles() {
        when(titleAuthorRepository.findTitleIdsByAuthorId(99L)).thenReturn(List.of());

        assertThat(useCase.execute(null, null, null, 99L, SortCriteria.ALPHABETICAL, page, null, 0))
                .isEmpty();
        verifyNoInteractions(titleRepository, localeResolutionService);
    }
}
