package com.toonlira.application.comment.usecase;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.toonlira.application.comment.port.CommentRepositoryPort;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;
import com.toonlira.shared.application.i18n.LocaleResolutionService;

import lombok.RequiredArgsConstructor;

/**
 * Retorna os comentários de um alvo (obra/título, resenha ou tópico de fórum),
 * particionados pelo idioma de exibição (UGC i18n).
 * <p>
 * {@link #executeRoots} retorna apenas comentários raiz ({@code parentCommentId == null})
 * para paginação determinística + lazy-load de respostas sob demanda (DT-50).
 */
@Service
@RequiredArgsConstructor
public class GetCommentsByTargetUseCase {
    private final CommentRepositoryPort commentRepository;
    private final LocaleResolutionService localeResolver;

    public Page<Comment> execute(CommentTarget targetType, String targetId, Pageable pageable) {
        return execute(targetType, targetId, pageable, false);
    }

    /**
     * @param crossLanguage {@code true} bypassa partição UGC (admin moderação).
     */
    public Page<Comment> execute(CommentTarget targetType, String targetId, Pageable pageable, boolean crossLanguage) {
        return crossLanguage
                ? commentRepository.findByTargetTypeAndTargetId(targetType, targetId, pageable)
                : commentRepository.findByTargetTypeAndTargetIdAndLanguageIn(
                        targetType, targetId, localeResolver.currentContentLanguageTags(), pageable);
    }

    public Page<Comment> executeRoots(
            CommentTarget targetType, String targetId, Pageable pageable, boolean crossLanguage) {
        return crossLanguage
                ? commentRepository.findRootsByTargetTypeAndTargetId(targetType, targetId, pageable)
                : commentRepository.findRootsByTargetTypeAndTargetIdAndLanguageIn(
                        targetType, targetId, localeResolver.currentContentLanguageTags(), pageable);
    }
}
