package com.toonlira.presentation.comment.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.toonlira.application.comment.usecase.CastCommentVoteUseCase;
import com.toonlira.application.comment.usecase.CreateCommentUseCase;
import com.toonlira.application.comment.usecase.DeleteCommentUseCase;
import com.toonlira.application.comment.usecase.GetCommentRepliesUseCase;
import com.toonlira.application.comment.usecase.GetCommentsByTargetUseCase;
import com.toonlira.application.comment.usecase.GetUserCommentVotesUseCase;
import com.toonlira.application.comment.usecase.RemoveCommentVoteUseCase;
import com.toonlira.application.comment.usecase.UpdateCommentUseCase;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;
import com.toonlira.presentation.comment.dto.CommentResponse;
import com.toonlira.presentation.comment.dto.CreateCommentRequest;
import com.toonlira.presentation.comment.dto.UpdateCommentRequest;
import com.toonlira.presentation.comment.mapper.CommentMapper;
import com.toonlira.shared.domain.vote.VoteValue;
import com.toonlira.shared.dto.ApiResponse;
import com.toonlira.shared.dto.PageResponse;
import com.toonlira.shared.dto.VoteRequest;
import com.toonlira.shared.dto.VoteResponse;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.web.CurrentUserId;
import com.toonlira.shared.web.PageParams;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Controller de comentários unificados (obra, capítulo, notícia, resenha, tópico de fórum).
 * <p>
 * GET é público; POST/PUT/DELETE/voto requerem autenticação.
 */
@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
@Tag(name = "Comments", description = "Comentários unificados (obra, capítulo, notícia, resenha, fórum)")
public class CommentController {

    /** Teto de IDs por consulta em {@code /user-votes} — limita o tamanho do {@code $in}. */
    private static final int MAX_USER_VOTES_LOOKUP = 100;

    private final GetCommentsByTargetUseCase getCommentsByTargetUseCase;
    private final GetCommentRepliesUseCase getCommentRepliesUseCase;
    private final CreateCommentUseCase createCommentUseCase;
    private final UpdateCommentUseCase updateCommentUseCase;
    private final DeleteCommentUseCase deleteCommentUseCase;
    private final CastCommentVoteUseCase castCommentVoteUseCase;
    private final RemoveCommentVoteUseCase removeCommentVoteUseCase;
    private final GetUserCommentVotesUseCase getUserCommentVotesUseCase;

    @GetMapping("/target/{targetType}/{targetId}")
    @Operation(summary = "Listar comentários por alvo",
            description = "Comentários de um alvo (TITLE/CHAPTER/NEWS/REVIEW/FORUM_TOPIC) com paginação. rootsOnly=true pagina apenas raízes com replyCount.")
    public ResponseEntity<ApiResponse<PageResponse<CommentResponse>>> getByTarget(
            @PathVariable String targetType,
            @PathVariable String targetId,
            @PageParams(defaultSort = "createdAt", defaultDirection = "desc",
                    allow = {"createdAt", "updatedAt", "upvotes"})
            Pageable pageable,
            @RequestParam(required = false) String language,
            @RequestParam(defaultValue = "false") boolean rootsOnly
    ) {
        boolean crossLanguage = "all".equalsIgnoreCase(language);
        CommentTarget target = CommentTarget.fromValue(targetType);
        Page<Comment> result = rootsOnly
                ? getCommentsByTargetUseCase.executeRoots(target, targetId, pageable, crossLanguage)
                : getCommentsByTargetUseCase.execute(target, targetId, pageable, crossLanguage);

        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(mapWithReplyCounts(result))));
    }

    @GetMapping("/title/{titleId}")
    @Operation(summary = "Listar comentários de um título",
            description = "Atalho para targetType=TITLE. Mantido para compatibilidade.")
    public ResponseEntity<ApiResponse<PageResponse<CommentResponse>>> getByTitle(
            @PathVariable String titleId,
            @PageParams(defaultSort = "createdAt", defaultDirection = "desc",
                    allow = {"createdAt", "updatedAt", "upvotes"})
            Pageable pageable,
            @RequestParam(required = false) String language,
            @RequestParam(defaultValue = "false") boolean rootsOnly
    ) {
        boolean crossLanguage = "all".equalsIgnoreCase(language);
        Page<Comment> result = rootsOnly
                ? getCommentsByTargetUseCase.executeRoots(CommentTarget.TITLE, titleId, pageable, crossLanguage)
                : getCommentsByTargetUseCase.execute(CommentTarget.TITLE, titleId, pageable, crossLanguage);

        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(mapWithReplyCounts(result))));
    }

    @GetMapping("/{id}/replies")
    @Operation(summary = "Listar respostas de um comentário",
            description = "Carrega paginado um nível de respostas filhas de um comentário pai com os respectivos replyCount (DT-50).")
    public ResponseEntity<ApiResponse<PageResponse<CommentResponse>>> getReplies(
            @PathVariable String id,
            @PageParams(defaultSort = "createdAt", defaultDirection = "asc",
                    allow = {"createdAt", "upvotes"})
            Pageable pageable
    ) {
        Page<Comment> replies = getCommentRepliesUseCase.execute(id, pageable);
        return ResponseEntity.ok(ApiResponse.success(PageResponse.from(mapWithReplyCounts(replies))));
    }

    @PostMapping
    @Operation(summary = "Criar comentário", description = "Cria um comentário (root ou resposta) em qualquer alvo")
    public ResponseEntity<ApiResponse<CommentResponse>> create(
            @Valid @RequestBody CreateCommentRequest request,
            @CurrentUserId UUID userId
    ) {
        var input = new CreateCommentUseCase.CreateCommentInput(
                CommentTarget.fromValue(request.targetType()),
                request.targetId(),
                request.textContent(),
                request.imageContent(),
                request.parentCommentId(),
                userId
        );
        var comment = createCommentUseCase.execute(input);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(CommentMapper.toResponse(comment)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar comentário", description = "Atualiza o conteúdo de um comentário existente")
    public ResponseEntity<ApiResponse<CommentResponse>> update(
            @PathVariable String id,
            @Valid @RequestBody UpdateCommentRequest request,
            @CurrentUserId UUID userId
    ) {
        var input = new UpdateCommentUseCase.UpdateCommentInput(id, request.textContent(), request.imageContent(), userId);
        var comment = updateCommentUseCase.execute(input);
        return ResponseEntity.ok(ApiResponse.success(CommentMapper.toResponse(comment)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir comentário", description = "Remove um comentário existente")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            @CurrentUserId UUID userId
    ) {
        deleteCommentUseCase.execute(id, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/vote")
    @Operation(summary = "Votar em comentário", description = "Registra voto up/down (toggle) no comentário")
    public ResponseEntity<ApiResponse<VoteResponse>> vote(
            @PathVariable String id,
            @Valid @RequestBody VoteRequest request,
            @CurrentUserId UUID userId
    ) {
        var result = castCommentVoteUseCase.execute(id, userId.toString(), VoteValue.fromValue(request.value()));
        return ResponseEntity.ok(ApiResponse.success(VoteResponse.from(result)));
    }

    @DeleteMapping("/{id}/vote")
    @Operation(summary = "Remover voto", description = "Remove o voto do usuário no comentário (idempotente)")
    public ResponseEntity<ApiResponse<VoteResponse>> removeVote(
            @PathVariable String id,
            @CurrentUserId UUID userId
    ) {
        var result = removeCommentVoteUseCase.execute(id, userId.toString());
        return ResponseEntity.ok(ApiResponse.success(VoteResponse.from(result)));
    }

    @GetMapping("/user-votes")
    @Operation(summary = "Votos do usuário", description = "Retorna os votos do usuário para uma lista de comentários (máx. 100 por consulta)")
    public ResponseEntity<ApiResponse<Map<String, String>>> getUserVotes(
            @RequestParam List<String> commentIds,
            @CurrentUserId UUID userId
    ) {
        if (commentIds.size() > MAX_USER_VOTES_LOOKUP) {
            throw new BusinessRuleException(
                    "Máximo de " + MAX_USER_VOTES_LOOKUP + " comentários por consulta", 400);
        }

        var votes = getUserCommentVotesUseCase.execute(commentIds, userId.toString());
        var mapped = votes.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().name().toLowerCase()
                ));
        return ResponseEntity.ok(ApiResponse.success(mapped));
    }

    private Page<CommentResponse> mapWithReplyCounts(Page<Comment> page) {
        List<String> ids = page.getContent().stream().map(Comment::getId).toList();
        Map<String, Long> replyCounts = getCommentRepliesUseCase.countRepliesByParentIds(ids);
        return page.map(comment -> CommentMapper.toResponse(comment, replyCounts.getOrDefault(comment.getId(), 0L)));
    }
}
