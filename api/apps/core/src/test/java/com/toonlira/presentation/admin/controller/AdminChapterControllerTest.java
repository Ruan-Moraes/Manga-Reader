package com.toonlira.presentation.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.manga.usecase.admin.AdminChapterUseCase;
import com.toonlira.application.manga.usecase.admin.AdminChapterUseCase.LegacyImportResult;
import com.toonlira.application.manga.usecase.admin.EnrichAdminChaptersUseCase;
import com.toonlira.application.manga.usecase.admin.EnrichAdminChaptersUseCase.Details;
import com.toonlira.domain.manga.entity.Chapter;
import com.toonlira.domain.manga.valueobject.ChapterStatus;
import com.toonlira.presentation.admin.dto.AdminChapterResponse;
import com.toonlira.presentation.admin.mapper.AdminChapterMapper;

@WebMvcTest(AdminChapterController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("AdminChapterController")
class AdminChapterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenPort tokenPort;

    @MockitoBean
    private AdminChapterUseCase useCase;

    @MockitoBean
    private EnrichAdminChaptersUseCase enrichment;

    @MockitoBean
    private AdminChapterMapper mapper;

    private UUID adminId;
    private Authentication auth;
    private Chapter sampleChapter;
    private AdminChapterResponse sampleResponse;

    @BeforeEach
    void setUp() {
        adminId = UUID.randomUUID();
        auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(adminId);

        sampleChapter = Chapter.builder()
                .id("ch-1")
                .titleId("title-1")
                .number("1")
                .status(ChapterStatus.DRAFT)
                .build();
        sampleResponse = new AdminChapterResponse(
                "ch-1", "title-1", "Berserk", "O Espadachim Negro", "1", 1,
                "Sinopse", "DRAFT", "pt-BR", null, null, null, 2, 2,
                null, null, 0L, 0.0, Instant.now(), Instant.now(),
                adminId.toString(), adminId.toString(), null, 1L, List.of()
        );
        Details enriched = new Details(sampleChapter, null, null);
        when(enrichment.execute(anyList())).thenReturn(List.of(enriched));
        when(mapper.toResponse(enriched)).thenReturn(sampleResponse);
    }

    @Test
    @DisplayName("GET /api/admin/chapters — lista capítulos paginados")
    void deveListar() throws Exception {
        when(useCase.list(any(), any(), any(), any(), any(), anyBoolean(), any()))
                .thenReturn(new PageImpl<>(List.of(sampleChapter), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/admin/chapters")
                        .param("titleId", "title-1")
                        .param("sort", "publishedAt")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value("ch-1"));
    }

    @Test
    @DisplayName("GET /api/admin/chapters/{id} — retorna detalhe do capítulo")
    void deveBuscarPorId() throws Exception {
        when(useCase.get("ch-1")).thenReturn(sampleChapter);

        mockMvc.perform(get("/api/admin/chapters/ch-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.number").value("1"));
    }

    @Test
    @DisplayName("POST /api/admin/chapters — cria capítulo")
    void deveCriar() throws Exception {
        when(useCase.create(any(), eq(adminId))).thenReturn(sampleChapter);

        mockMvc.perform(post("/api/admin/chapters")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titleId": "title-1",
                                  "title": "O Espadachim Negro",
                                  "number": "1",
                                  "displayOrder": 1,
                                  "status": "DRAFT",
                                  "contentLanguage": "pt-BR"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("PATCH /api/admin/chapters/{id} — atualiza capítulo")
    void deveAtualizar() throws Exception {
        when(useCase.update(eq("ch-1"), any(), eq(adminId))).thenReturn(sampleChapter);

        mockMvc.perform(patch("/api/admin/chapters/ch-1")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Novo Título\", \"number\": \"1.5\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("POST /api/admin/chapters/{id}/status — altera status do capítulo")
    void deveAlterarStatus() throws Exception {
        when(useCase.changeStatus(eq("ch-1"), eq(ChapterStatus.PUBLISHED), any(), eq(adminId)))
                .thenReturn(sampleChapter);

        mockMvc.perform(post("/api/admin/chapters/ch-1/status")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"PUBLISHED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("POST /api/admin/chapters/{id}/duplicate — duplica capítulo")
    void deveDuplicar() throws Exception {
        when(useCase.duplicate("ch-1", adminId)).thenReturn(sampleChapter);

        mockMvc.perform(post("/api/admin/chapters/ch-1/duplicate").principal(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("POST /api/admin/chapters/reorder — reordena capítulos e retorna 204")
    void deveReordenar() throws Exception {
        mockMvc.perform(post("/api/admin/chapters/reorder")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titleId\": \"title-1\", \"orderedIds\": [\"ch-2\", \"ch-1\"]}"))
                .andExpect(status().isNoContent());

        verify(useCase).reorder("title-1", List.of("ch-2", "ch-1"), adminId);
    }

    @Test
    @DisplayName("DELETE /api/admin/chapters/{id} — executa soft delete e retorna 204")
    void deveExcluir() throws Exception {
        mockMvc.perform(delete("/api/admin/chapters/ch-1").principal(auth))
                .andExpect(status().isNoContent());

        verify(useCase).softDelete("ch-1", adminId);
    }

    @Test
    @DisplayName("POST /api/admin/chapters/import-legacy — importa capítulos legados")
    void deveImportarLegado() throws Exception {
        when(useCase.importLegacy(anyList(), eq(adminId)))
                .thenReturn(new LegacyImportResult(List.of("ch-1"), List.of(), List.of()));

        mockMvc.perform(post("/api/admin/chapters/import-legacy")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chapters": [
                                    {
                                      "legacyId": "leg-1",
                                      "titleId": "title-1",
                                      "title": "Cap 1",
                                      "number": "1",
                                      "displayOrder": 1,
                                      "status": "DRAFT",
                                      "pages": []
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accepted[0]").value("ch-1"));
    }

    @Test
    @DisplayName("POST /api/admin/chapters/{id}/pages — adiciona páginas")
    void deveAdicionarPaginas() throws Exception {
        when(useCase.addPages(eq("ch-1"), anyList(), eq(adminId))).thenReturn(sampleChapter);

        mockMvc.perform(post("/api/admin/chapters/ch-1/pages")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pages": [
                                    {
                                      "originalFilename": "01.webp",
                                      "imageUrl": "https://cdn.toonlira.com/01.webp",
                                      "width": 800,
                                      "height": 1200,
                                      "fileSize": 1024,
                                      "format": "webp"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("PATCH /api/admin/chapters/{id}/pages/{pageId} — substitui página")
    void deveSubstituirPagina() throws Exception {
        when(useCase.replacePage(eq("ch-1"), eq("p-1"), any(), eq(adminId))).thenReturn(sampleChapter);

        mockMvc.perform(patch("/api/admin/chapters/ch-1/pages/p-1")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "originalFilename": "01-new.webp",
                                  "imageUrl": "https://cdn.toonlira.com/01-new.webp",
                                  "width": 800,
                                  "height": 1200,
                                  "fileSize": 2048,
                                  "format": "webp"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("DELETE /api/admin/chapters/{id}/pages/{pageId} — remove página única")
    void deveRemoverPagina() throws Exception {
        when(useCase.removePages("ch-1", List.of("p-1"), adminId)).thenReturn(sampleChapter);

        mockMvc.perform(delete("/api/admin/chapters/ch-1/pages/p-1").principal(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("POST /api/admin/chapters/{id}/pages/bulk-delete — remove páginas em lote")
    void deveRemoverPaginasEmLote() throws Exception {
        when(useCase.removePages("ch-1", List.of("p-1", "p-2"), adminId)).thenReturn(sampleChapter);

        mockMvc.perform(post("/api/admin/chapters/ch-1/pages/bulk-delete")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pageIds\": [\"p-1\", \"p-2\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }

    @Test
    @DisplayName("POST /api/admin/chapters/{id}/pages/reorder — reordena páginas")
    void deveReordenarPaginas() throws Exception {
        when(useCase.reorderPages("ch-1", List.of("p-2", "p-1"), adminId)).thenReturn(sampleChapter);

        mockMvc.perform(post("/api/admin/chapters/ch-1/pages/reorder")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderedIds\": [\"p-2\", \"p-1\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("ch-1"));
    }
}
