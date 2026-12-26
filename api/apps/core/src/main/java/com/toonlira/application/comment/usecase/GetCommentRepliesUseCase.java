package com.toonlira.application.comment.usecase;

import java.util.Collection;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.toonlira.application.comment.port.CommentRepositoryPort;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Busca paginada de respostas diretas de um comentário pai e contagem em lote de
 * respostas filhas para expansão progressiva de threads profundas (DT-50).
 */
@Service
@RequiredArgsConstructor
public class GetCommentRepliesUseCase {
    private final CommentRepositoryPort commentRepository;

    public Page<Comment> execute(String parentCommentId, Pageable pageable) {
        commentRepository.findById(parentCommentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment", "id", parentCommentId));

        return commentRepository.findByParentCommentId(parentCommentId, pageable);
    }

    public Map<String, Long> countRepliesByParentIds(Collection<String> parentIds) {
        if (parentIds == null || parentIds.isEmpty()) {
            return Map.of();
        }
        return commentRepository.countByParentCommentIdIn(parentIds);
    }
}
