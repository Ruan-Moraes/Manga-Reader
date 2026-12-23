package com.toonlira.presentation.comment.controller;

import com.toonlira.shared.web.PageableWebConfig;

import org.springframework.context.annotation.Import;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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
import com.toonlira.shared.application.vote.VoteResult;
import com.toonlira.shared.domain.vote.VoteValue;
import com.toonlira.application.auth.port.TokenPort;

@WebMvcTest(CommentController.class)
@Import(PageableWebConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("CommentController")
class CommentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetCommentsByTargetUseCase getCommentsByTargetUseCase;

    @MockitoBean
    private GetCommentRepliesUseCase getCommentRepliesUseCase;

    @MockitoBean
    private CreateCommentUseCase createCommentUseCase;

    @MockitoBean
    private UpdateCommentUseCase updateCommentUseCase;

    @MockitoBean
    private DeleteCommentUseCase deleteCommentUseCase;

    @MockitoBean
    private CastCommentVoteUseCase castCommentVoteUseCase;

    @MockitoBean
    private RemoveCommentVoteUseCase removeCommentVoteUseCase;

    @MockitoBean
    private GetUserCommentVotesUseCase getUserCommentVotesUseCase;

    @MockitoBean
    private TokenPort tokenPort;

    private final UUID USER_ID = UUID.randomUUID();

    private Authentication mockAuth() {
        Authentication auth = org.mockito.Mockito.mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(USER_ID);
        return auth;
    }

    private Comment buildComment(String id) {
        return Comment.builder()
                .id(id)
                .targetType(CommentTarget.TITLE)
                .targetId("title-1")
                .userId(USER_ID.toString())
                .userName("Ruan")
                .textContent("Ótimo capítulo!")
                .upvotes(5)
                .downvotes(1)
                .createdAt(LocalDateTime.of(2026, 3, 10, 14, 0))
                .build();
    }

    @Nested
    @DisplayName("GET /api/comments/title/{titleId}")
    class GetByTitle {

        @Test
        @DisplayName("Deve retornar 200 com comentários paginados")
        void deveRetornar200ComComentarios() throws Exception {
            var comments = List.of(buildComment("c1"), buildComment("c2"));
            when(getCommentsByTargetUseCase.execute(eq(CommentTarget.TITLE), eq("title-1"),
                    any(Pageable.class), org.mockito.ArgumentMatchers.anyBoolean()))
                    .thenReturn(new PageImpl<>(comments));

            mockMvc.perform(get("/api/comments/title/title-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.content.length()").value(2))
                    .andExpect(jsonPath("$.data.content[0].userName").value("Ruan"));
        }

        @Test
        @DisplayName("Deve retornar página vazia")
        void deveRetornarPaginaVazia() throws Exception {
            when(getCommentsByTargetUseCase.execute(eq(CommentTarget.TITLE), eq("title-x"),
                    any(Pageable.class), org.mockito.ArgumentMatchers.anyBoolean()))
                    .thenReturn(new PageImpl<>(List.of()));

            mockMvc.perform(get("/api/comments/title/title-x"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content").isEmpty());
        }
    }

    @Nested
    @DisplayName("POST /api/comments")
    class Create {

        @Test
        @DisplayName("Deve retornar 201 ao criar comentário")
        void deveRetornar201() throws Exception {
            var comment = buildComment("new-id");
            when(createCommentUseCase.execute(any())).thenReturn(comment);

            mockMvc.perform(post("/api/comments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"targetType": "TITLE", "targetId": "title-1", "textContent": "Ótimo capítulo!"}
                                    """)
                            .principal(mockAuth()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.textContent").value("Ótimo capítulo!"));
        }

        @Test
        @DisplayName("Deve retornar 400 quando targetId está em branco")
        void deveRetornar400TargetIdEmBranco() throws Exception {
            mockMvc.perform(post("/api/comments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"targetType": "TITLE", "targetId": "", "textContent": "Comentário"}
                                    """)
                            .principal(mockAuth()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Deve retornar 201 quando comentário tem apenas imagem")
        void deveRetornar201ComApenasImagem() throws Exception {
            var comment = buildComment("new-id");
            comment.setTextContent(null);
            comment.setImageContent("https://example.com/img.png");
            when(createCommentUseCase.execute(any())).thenReturn(comment);

            mockMvc.perform(post("/api/comments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"targetType": "TITLE", "targetId": "title-1", "imageContent": "https://example.com/img.png"}
                                    """)
                            .principal(mockAuth()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.imageContent").value("https://example.com/img.png"));
        }
    }

    @Nested
    @DisplayName("PUT /api/comments/{id}")
    class Update {

        @Test
        @DisplayName("Deve retornar 200 ao atualizar comentário")
        void deveRetornar200() throws Exception {
            var updated = buildComment("c1");
            when(updateCommentUseCase.execute(any())).thenReturn(updated);

            mockMvc.perform(put("/api/comments/c1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"textContent": "Texto atualizado"}
                                    """)
                            .principal(mockAuth()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Deve retornar 200 ao atualizar apenas imagem")
        void deveRetornar200AoAtualizarApenasImagem() throws Exception {
            var updated = buildComment("c1");
            updated.setTextContent(null);
            updated.setImageContent("https://example.com/img.png");
            when(updateCommentUseCase.execute(any())).thenReturn(updated);

            mockMvc.perform(put("/api/comments/c1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"imageContent": "https://example.com/img.png"}
                                    """)
                            .principal(mockAuth()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.imageContent").value("https://example.com/img.png"));
        }
    }

    @Nested
    @DisplayName("DELETE /api/comments/{id}")
    class Delete {

        @Test
        @DisplayName("Deve retornar 204 ao excluir comentário")
        void deveRetornar204() throws Exception {
            mockMvc.perform(delete("/api/comments/c1")
                            .principal(mockAuth()))
                    .andExpect(status().isNoContent());

            verify(deleteCommentUseCase).execute("c1", USER_ID);
        }
    }

    @Nested
    @DisplayName("POST /api/comments/{id}/vote")
    class Vote {

        @Test
        @DisplayName("Deve retornar 200 com contadores e myVote ao votar 'up'")
        void deveRetornar200AoVotar() throws Exception {
            when(castCommentVoteUseCase.execute(eq("c1"), eq(USER_ID.toString()), eq(VoteValue.UP)))
                    .thenReturn(new VoteResult(6, 1, VoteValue.UP));

            mockMvc.perform(post("/api/comments/c1/vote")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"value": "up"}
                                    """)
                            .principal(mockAuth()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.upvotes").value(6))
                    .andExpect(jsonPath("$.data.myVote").value("up"));
        }

        @Test
        @DisplayName("Deve retornar 400 quando value é inválido")
        void deveRetornar400ValueInvalido() throws Exception {
            mockMvc.perform(post("/api/comments/c1/vote")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"value": "sideways"}
                                    """)
                            .principal(mockAuth()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Deve retornar 200 e myVote nulo ao remover o voto")
        void deveRetornar200AoRemoverVoto() throws Exception {
            when(removeCommentVoteUseCase.execute("c1", USER_ID.toString()))
                    .thenReturn(new VoteResult(5, 1, null));

            mockMvc.perform(delete("/api/comments/c1/vote").principal(mockAuth()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.upvotes").value(5))
                    .andExpect(jsonPath("$.data.myVote").doesNotExist());
        }
    }

    @Nested
    @DisplayName("GET /api/comments/user-votes")
    class UserVotes {

        @Test
        @DisplayName("Deve retornar 200 com mapa de votos")
        void deveRetornar200ComVotos() throws Exception {
            when(getUserCommentVotesUseCase.execute(List.of("c1", "c2"), USER_ID.toString()))
                    .thenReturn(Map.of("c1", VoteValue.UP, "c2", VoteValue.DOWN));

            mockMvc.perform(get("/api/comments/user-votes")
                            .param("commentIds", "c1", "c2")
                            .principal(mockAuth()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.c1").value("up"))
                    .andExpect(jsonPath("$.data.c2").value("down"));
        }

        @Test
        @DisplayName("Deve retornar 200 com mapa vazio")
        void deveRetornar200ComMapaVazio() throws Exception {
            when(getUserCommentVotesUseCase.execute(List.of("c1"), USER_ID.toString()))
                    .thenReturn(Map.of());

            mockMvc.perform(get("/api/comments/user-votes")
                            .param("commentIds", "c1")
                            .principal(mockAuth()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").isEmpty());
        }

        @Test
        @DisplayName("Deve retornar 400 quando excede o teto de 100 IDs")
        void deveRetornar400AcimaDoTeto() throws Exception {
            String[] ids = new String[101];
            for (int i = 0; i < ids.length; i++) {
                ids[i] = "c" + i;
            }

            mockMvc.perform(get("/api/comments/user-votes")
                            .param("commentIds", ids)
                            .principal(mockAuth()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));

            verifyNoInteractions(getUserCommentVotesUseCase);
        }
    }

    @Nested
    @DisplayName("DT-50 — rootsOnly & GET /api/comments/{id}/replies")
    class ThreadReplies {

        @Test
        @DisplayName("rootsOnly=true deve buscar apenas raízes com replyCount agregado")
        void deveListarRaizesComReplyCount() throws Exception {
            var root = buildComment("root-1");
            when(getCommentsByTargetUseCase.executeRoots(eq(CommentTarget.TITLE), eq("title-1"),
                    any(Pageable.class), eq(false)))
                    .thenReturn(new PageImpl<>(List.of(root)));
            when(getCommentRepliesUseCase.countRepliesByParentIds(List.of("root-1")))
                    .thenReturn(Map.of("root-1", 4L));

            mockMvc.perform(get("/api/comments/target/TITLE/title-1").param("rootsOnly", "true"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].id").value("root-1"))
                    .andExpect(jsonPath("$.data.content[0].replyCount").value(4));
        }

        @Test
        @DisplayName("GET /api/comments/{id}/replies deve retornar página de respostas filhas")
        void deveListarRespostasFilhasPaginadas() throws Exception {
            var reply = buildComment("reply-1");
            reply.setParentCommentId("root-1");
            when(getCommentRepliesUseCase.execute(eq("root-1"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(reply)));
            when(getCommentRepliesUseCase.countRepliesByParentIds(List.of("reply-1")))
                    .thenReturn(Map.of("reply-1", 2L));

            mockMvc.perform(get("/api/comments/root-1/replies"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].id").value("reply-1"))
                    .andExpect(jsonPath("$.data.content[0].parentCommentId").value("root-1"))
                    .andExpect(jsonPath("$.data.content[0].replyCount").value(2));
        }
    }
}
