package com.toonlira.application.comment.port;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;

/**
 * Port de saída — acesso a dados de Comments unificados (MongoDB).
 * <p>
 * Consultas são polimórficas por {@code targetType} + {@code targetId}
 * (obra/título, resenha, tópico de fórum).
 */
public interface CommentRepositoryPort {
    List<Comment> findByTargetTypeAndTargetIdAndParentCommentIdIsNull(CommentTarget targetType, String targetId);

    Page<Comment> findRootsByTargetTypeAndTargetId(CommentTarget targetType, String targetId, Pageable pageable);

    Page<Comment> findRootsByTargetTypeAndTargetIdAndLanguageIn(
            CommentTarget targetType, String targetId, Collection<String> languages, Pageable pageable);

    List<Comment> findByTargetTypeAndTargetId(CommentTarget targetType, String targetId);

    List<Comment> findByParentCommentId(String parentCommentId);

    Page<Comment> findByParentCommentId(String parentCommentId, Pageable pageable);

    /**
     * Conta respostas diretas por comentário pai em uma única agregação {@code $group},
     * evitando N+1 ao listar raízes ou expandir níveis da árvore (DT-50).
     */
    Map<String, Long> countByParentCommentIdIn(Collection<String> parentCommentIds);

    Optional<Comment> findById(String id);

    Comment save(Comment comment);

    void deleteById(String id);

    Page<Comment> findByTargetTypeAndTargetId(CommentTarget targetType, String targetId, Pageable pageable);

    Page<Comment> findByTargetTypeAndTargetIdAndLanguageIn(
            CommentTarget targetType, String targetId, Collection<String> languages, Pageable pageable);

    /** Comentários do usuário num tipo de alvo (perfil lista só TITLE — links de obra). */
    Page<Comment> findByUserIdAndTargetType(String userId, CommentTarget targetType, Pageable pageable);

    long countByUserIdAndTargetType(String userId, CommentTarget targetType);

    long countByTargetTypeAndTargetId(CommentTarget targetType, String targetId);

    /** Remove todos os comentários de um alvo (cascata ao excluir o subject, ex.: tópico de fórum). */
    void deleteByTargetTypeAndTargetId(CommentTarget targetType, String targetId);
}
