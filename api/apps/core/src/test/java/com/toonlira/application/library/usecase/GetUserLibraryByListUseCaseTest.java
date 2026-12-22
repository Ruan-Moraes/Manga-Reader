package com.toonlira.application.library.usecase;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.toonlira.application.library.port.LibraryRepositoryPort;
import com.toonlira.application.library.service.LibraryVisibilityService;
import com.toonlira.application.manga.service.AdultContentAccessPolicy;
import com.toonlira.domain.library.entity.SavedManga;
import com.toonlira.domain.library.valueobject.ReadingListType;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetUserLibraryByListUseCase")
class GetUserLibraryByListUseCaseTest {

    @Mock
    private LibraryRepositoryPort libraryRepository;

    @Mock
    private LibraryVisibilityService libraryVisibilityService;

    @Mock
    private AdultContentAccessPolicy adultContentAccessPolicy;

    @InjectMocks
    private GetUserLibraryByListUseCase useCase;

    private final UUID USER_ID = UUID.randomUUID();
    private final UUID VIEWER_ID = UUID.randomUUID();

    @Test
    @DisplayName("Deve delegar ao repositório com userId, list, excludeAdult e pageable")
    void deveDelegarAoRepositorio() {
        Pageable pageable = PageRequest.of(0, 10);
        var mangas = List.of(
                SavedManga.builder().titleId("t1").name("One Piece").list(ReadingListType.LENDO).build(),
                SavedManga.builder().titleId("t2").name("Naruto").list(ReadingListType.LENDO).build()
        );
        when(libraryVisibilityService.canView(USER_ID, VIEWER_ID)).thenReturn(true);
        when(adultContentAccessPolicy.mustExcludeAdult(VIEWER_ID)).thenReturn(false);
        when(libraryRepository.findVisibleByUserIdAndList(USER_ID, ReadingListType.LENDO, false, pageable))
                .thenReturn(new PageImpl<>(mangas));

        var result = useCase.execute(USER_ID, VIEWER_ID, ReadingListType.LENDO, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent()).allSatisfy(m ->
                assertThat(m.getList()).isEqualTo(ReadingListType.LENDO));
    }

    @Test
    @DisplayName("DT-72: no modo HIDE delega excludeAdult=true direto à query SQL paginada por lista")
    void deveFiltrarAdultoPorListaEmSql() {
        Pageable pageable = PageRequest.of(0, 10);
        var mangas = List.of(
                SavedManga.builder().titleId("t1").name("Safe").list(ReadingListType.LENDO).build()
        );
        when(libraryVisibilityService.canView(USER_ID, VIEWER_ID)).thenReturn(true);
        when(adultContentAccessPolicy.mustExcludeAdult(VIEWER_ID)).thenReturn(true);
        when(libraryRepository.findVisibleByUserIdAndList(USER_ID, ReadingListType.LENDO, true, pageable))
                .thenReturn(new PageImpl<>(mangas, pageable, 1));

        var result = useCase.execute(USER_ID, VIEWER_ID, ReadingListType.LENDO, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Deve retornar página vazia quando lista não tem itens")
    void deveRetornarPaginaVazia() {
        Pageable pageable = PageRequest.of(0, 10);
        when(libraryVisibilityService.canView(USER_ID, USER_ID)).thenReturn(true);
        when(adultContentAccessPolicy.mustExcludeAdult(USER_ID)).thenReturn(false);
        when(libraryRepository.findVisibleByUserIdAndList(USER_ID, ReadingListType.QUERO_LER, false, pageable))
                .thenReturn(new PageImpl<>(List.of()));

        var result = useCase.execute(USER_ID, USER_ID, ReadingListType.QUERO_LER, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    @DisplayName("DT-49: deve retornar página vazia sem consultar o repositório quando biblioteca é privada para o viewer")
    void deveRetornarPaginaVaziaQuandoBibliotecaPrivada() {
        Pageable pageable = PageRequest.of(0, 10);
        when(libraryVisibilityService.canView(USER_ID, VIEWER_ID)).thenReturn(false);

        var result = useCase.execute(USER_ID, VIEWER_ID, ReadingListType.LENDO, pageable);

        assertThat(result.getContent()).isEmpty();
        verifyNoInteractions(libraryRepository);
    }
}
