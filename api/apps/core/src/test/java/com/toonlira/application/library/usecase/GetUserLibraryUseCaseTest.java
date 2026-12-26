package com.toonlira.application.library.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.toonlira.application.library.port.LibraryRepositoryPort;
import com.toonlira.application.library.service.LibraryVisibilityService;
import com.toonlira.application.manga.service.AdultContentAccessPolicy;
import com.toonlira.domain.library.entity.SavedManga;
import com.toonlira.domain.library.valueobject.ReadingListType;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetUserLibraryUseCase")
class GetUserLibraryUseCaseTest {

    @Mock
    private LibraryRepositoryPort libraryRepository;

    @Mock
    private LibraryVisibilityService libraryVisibilityService;

    @Mock
    private AdultContentAccessPolicy adultContentAccessPolicy;

    @InjectMocks
    private GetUserLibraryUseCase getUserLibraryUseCase;

    private final UUID USER_ID = UUID.randomUUID();
    private final UUID VIEWER_ID = UUID.randomUUID();

    @Test
    @DisplayName("Deve retornar página de mangás salvos paginada em SQL quando viewer pode ver")
    void deveRetornarPaginaDeMangasSalvos() {
        Pageable pageable = PageRequest.of(0, 10);
        List<SavedManga> items = List.of(
                SavedManga.builder().titleId("t1").name("Naruto").list(ReadingListType.LENDO).build(),
                SavedManga.builder().titleId("t2").name("One Piece").list(ReadingListType.QUERO_LER).build()
        );
        Page<SavedManga> page = new PageImpl<>(items, pageable, 2);

        when(libraryVisibilityService.canView(USER_ID, VIEWER_ID)).thenReturn(true);
        when(adultContentAccessPolicy.mustExcludeAdult(VIEWER_ID)).thenReturn(false);
        when(libraryRepository.findVisibleByUserId(USER_ID, false, pageable)).thenReturn(page);

        Page<SavedManga> result = getUserLibraryUseCase.execute(USER_ID, VIEWER_ID, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        verify(libraryRepository).findVisibleByUserId(USER_ID, false, pageable);
    }

    @Test
    @DisplayName("DT-72: no modo HIDE delega excludeAdult=true direto à query SQL paginada")
    void deveFiltrarAdultoNaQueryPaginada() {
        Pageable pageable = PageRequest.of(0, 5);
        List<SavedManga> items = List.of(
                SavedManga.builder().titleId("t1").name("Safe").list(ReadingListType.LENDO).adult(false).build()
        );
        Page<SavedManga> page = new PageImpl<>(items, pageable, 1);

        when(libraryVisibilityService.canView(USER_ID, VIEWER_ID)).thenReturn(true);
        when(adultContentAccessPolicy.mustExcludeAdult(VIEWER_ID)).thenReturn(true);
        when(libraryRepository.findVisibleByUserId(USER_ID, true, pageable)).thenReturn(page);

        Page<SavedManga> result = getUserLibraryUseCase.execute(USER_ID, VIEWER_ID, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(libraryRepository).findVisibleByUserId(USER_ID, true, pageable);
    }

    @Test
    @DisplayName("Deve retornar página vazia quando biblioteca está vazia")
    void deveRetornarPaginaVaziaQuandoBibliotecaVazia() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<SavedManga> emptyPage = new PageImpl<>(List.of(), pageable, 0);

        when(libraryVisibilityService.canView(USER_ID, USER_ID)).thenReturn(true);
        when(adultContentAccessPolicy.mustExcludeAdult(USER_ID)).thenReturn(false);
        when(libraryRepository.findVisibleByUserId(USER_ID, false, pageable)).thenReturn(emptyPage);

        Page<SavedManga> result = getUserLibraryUseCase.execute(USER_ID, USER_ID, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("DT-49: deve retornar página vazia sem consultar o repositório quando biblioteca é privada para o viewer")
    void deveRetornarPaginaVaziaQuandoBibliotecaPrivada() {
        Pageable pageable = PageRequest.of(0, 10);
        when(libraryVisibilityService.canView(USER_ID, VIEWER_ID)).thenReturn(false);

        Page<SavedManga> result = getUserLibraryUseCase.execute(USER_ID, VIEWER_ID, pageable);

        assertThat(result.getContent()).isEmpty();
        verifyNoInteractions(libraryRepository);
    }

    @Test
    @DisplayName("DT-49: viewer anônimo (null) segue a mesma checagem de visibilidade")
    void deveChecarVisibilidadeParaViewerAnonimo() {
        Pageable pageable = PageRequest.of(0, 10);
        when(libraryVisibilityService.canView(USER_ID, null)).thenReturn(false);

        Page<SavedManga> result = getUserLibraryUseCase.execute(USER_ID, null, pageable);

        assertThat(result.getContent()).isEmpty();
        verifyNoInteractions(libraryRepository);
    }
}
