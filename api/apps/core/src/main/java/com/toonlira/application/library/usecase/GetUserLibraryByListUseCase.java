package com.toonlira.application.library.usecase;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.library.port.LibraryRepositoryPort;
import com.toonlira.application.library.service.LibraryVisibilityService;
import com.toonlira.application.manga.service.AdultContentAccessPolicy;
import com.toonlira.domain.library.entity.SavedManga;
import com.toonlira.domain.library.valueobject.ReadingListType;

import lombok.RequiredArgsConstructor;

/**
 * Retorna mangás salvos filtrados por tipo de lista de leitura, com paginação
 * e elegibilidade adulta resolvidas diretamente em SQL (DT-72).
 * <p>
 * DT-49: quando o viewer não é o dono, respeita {@code libraryVisibility}
 * (biblioteca privada ⇒ página vazia, mesmo contrato do perfil enriquecido).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class GetUserLibraryByListUseCase {
    private final LibraryRepositoryPort libraryRepository;
    private final LibraryVisibilityService libraryVisibilityService;
    private final AdultContentAccessPolicy adultContentAccessPolicy;

    public Page<SavedManga> execute(UUID userId, UUID viewerUserId, ReadingListType list, Pageable pageable) {
        if (!libraryVisibilityService.canView(userId, viewerUserId)) {
            return Page.empty(pageable);
        }

        boolean excludeAdult = adultContentAccessPolicy.mustExcludeAdult(viewerUserId);
        return libraryRepository.findVisibleByUserIdAndList(userId, list, excludeAdult, pageable);
    }
}
