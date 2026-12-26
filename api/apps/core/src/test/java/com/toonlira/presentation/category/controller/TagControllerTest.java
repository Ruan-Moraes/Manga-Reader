package com.toonlira.presentation.category.controller;



import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.category.usecase.CreateTagUseCase;
import com.toonlira.application.category.usecase.DeleteTagUseCase;
import com.toonlira.application.category.usecase.GetTagByIdUseCase;
import com.toonlira.application.category.usecase.GetTagsUseCase;
import com.toonlira.application.category.usecase.SearchTagsUseCase;
import com.toonlira.application.category.usecase.UpdateTagUseCase;
import com.toonlira.domain.category.entity.Tag;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

@WebMvcTest(TagController.class)
@org.springframework.context.annotation.Import({
        com.toonlira.presentation.category.mapper.TagMapper.class,
        com.toonlira.presentation.shared.mapper.LocalizedMappingHelper.class, com.toonlira.shared.web.PageableWebConfig.class})
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("TagController")
class TagControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetTagsUseCase getTagsUseCase;

    @MockitoBean
    private GetTagByIdUseCase getTagByIdUseCase;

    @MockitoBean
    private SearchTagsUseCase searchTagsUseCase;

    @MockitoBean
    private CreateTagUseCase createTagUseCase;

    @MockitoBean
    private UpdateTagUseCase updateTagUseCase;

    @MockitoBean
    private DeleteTagUseCase deleteTagUseCase;

    @MockitoBean
    private TokenPort tokenPort;

    @MockitoBean
    private com.toonlira.shared.application.i18n.LocaleResolutionService localeResolver;

    @BeforeEach
    void stubLocaleResolver() {
        when(localeResolver.resolve(any(LocalizedString.class)))
                .thenAnswer(inv -> {
                    LocalizedString s = inv.getArgument(0);
                    return s == null ? "" : s.resolve(java.util.Locale.forLanguageTag("pt-BR"));
                });
    }

    private static Tag tag(Long id, String pt) {
        return Tag.builder().id(id).label(LocalizedString.ofDefault(pt)).build();
    }

    @Nested
    @DisplayName("GET /api/tags")
    class GetAll {

        @Test
        @DisplayName("Deve retornar 200 com página de tags")
        void deveRetornar200ComPagina() throws Exception {
            var tags = List.of(tag(1L, "Ação"), tag(2L, "Aventura"));
            when(getTagsUseCase.execute(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(tags));

            mockMvc.perform(get("/api/tags"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.content").isArray())
                    .andExpect(jsonPath("$.data.content.length()").value(2))
                    .andExpect(jsonPath("$.data.content[0].value").value(1))
                    .andExpect(jsonPath("$.data.content[0].label").value("Ação"));
        }

        @Test
        @DisplayName("Deve retornar página vazia")
        void deveRetornarPaginaVazia() throws Exception {
            when(getTagsUseCase.execute(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            mockMvc.perform(get("/api/tags"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content").isEmpty())
                    .andExpect(jsonPath("$.data.totalElements").value(0));
        }
    }

    @Nested
    @DisplayName("GET /api/tags/{id}")
    class GetById {

        @Test
        @DisplayName("Deve retornar 200 com tag encontrada")
        void deveRetornar200ComTag() throws Exception {
            when(getTagByIdUseCase.execute(1L)).thenReturn(tag(1L, "Romance"));

            mockMvc.perform(get("/api/tags/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.value").value(1))
                    .andExpect(jsonPath("$.data.label").value("Romance"));
        }

        @Test
        @DisplayName("Deve retornar 404 quando tag não existe")
        void deveRetornar404() throws Exception {
            when(getTagByIdUseCase.execute(999L))
                    .thenThrow(new ResourceNotFoundException("Tag", "id", "999"));

            mockMvc.perform(get("/api/tags/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                    .andExpect(jsonPath("$.statusCode").value(404));
        }
    }

    @Nested
    @DisplayName("GET /api/tags/search")
    class Search {

        @Test
        @DisplayName("Deve retornar 200 com resultados da busca")
        void deveRetornar200ComResultados() throws Exception {
            var tags = List.of(tag(1L, "Aventura"));
            when(searchTagsUseCase.execute(eq("aven"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(tags));

            mockMvc.perform(get("/api/tags/search").param("q", "aven"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content.length()").value(1))
                    .andExpect(jsonPath("$.data.content[0].label").value("Aventura"));
        }
    }

    @Nested
    @DisplayName("POST /api/tags")
    class Create {

        @Test
        @DisplayName("Deve retornar 201 ao criar tag")
        void deveRetornar201AoCriarTag() throws Exception {
            when(createTagUseCase.execute(anyMap())).thenReturn(tag(1L, "Nova Tag"));

            mockMvc.perform(post("/api/tags")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"label\":{\"pt-BR\":\"Nova Tag\"}}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.value").value(1))
                    .andExpect(jsonPath("$.data.label").value("Nova Tag"));
        }

        @Test
        @DisplayName("Deve retornar 400 quando label ausente")
        void deveRetornar400QuandoLabelAusente() throws Exception {
            mockMvc.perform(post("/api/tags")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("VALIDATION_FIELD_ERROR"))
                    .andExpect(jsonPath("$.statusCode").value(400))
                    .andExpect(jsonPath("$.fieldErrors").isNotEmpty());
        }
    }

    @Nested
    @DisplayName("PUT /api/tags/{id}")
    class Update {

        @Test
        @DisplayName("Deve retornar 200 ao atualizar tag")
        void deveRetornar200AoAtualizarTag() throws Exception {
            when(updateTagUseCase.execute(eq(1L), anyMap())).thenReturn(tag(1L, "Atualizada"));

            mockMvc.perform(put("/api/tags/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"label\":{\"pt-BR\":\"Atualizada\"}}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.label").value("Atualizada"));
        }

        @Test
        @DisplayName("Deve retornar 404 quando tag nao existe")
        void deveRetornar404QuandoTagNaoExiste() throws Exception {
            when(updateTagUseCase.execute(eq(999L), anyMap()))
                    .thenThrow(new ResourceNotFoundException("Tag", "id", "999"));

            mockMvc.perform(put("/api/tags/999")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"label\":{\"pt-BR\":\"Qualquer\"}}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                    .andExpect(jsonPath("$.statusCode").value(404));
        }
    }

    @Nested
    @DisplayName("DELETE /api/tags/{id}")
    class Delete {

        @Test
        @DisplayName("Deve retornar 204 ao deletar tag")
        void deveRetornar204AoDeletarTag() throws Exception {
            doNothing().when(deleteTagUseCase).execute(1L);

            mockMvc.perform(delete("/api/tags/1"))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("Deve retornar 404 quando tag nao existe")
        void deveRetornar404QuandoTagNaoExiste() throws Exception {
            doThrow(new ResourceNotFoundException("Tag", "id", "999"))
                    .when(deleteTagUseCase).execute(999L);

            mockMvc.perform(delete("/api/tags/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                    .andExpect(jsonPath("$.statusCode").value(404));
        }
    }

    @Nested
    @DisplayName("GET /api/tags/admin*")
    class AdminRead {

        @Test
        @DisplayName("GET /api/tags/admin — retorna lista paginada com mapas i18n")
        void deveListarAdmin() throws Exception {
            when(getTagsUseCase.execute(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(tag(1L, "Ação"))));

            mockMvc.perform(get("/api/tags/admin"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].value").value(1))
                    .andExpect(jsonPath("$.data.content[0].label['pt-BR']").value("Ação"));
        }

        @Test
        @DisplayName("GET /api/tags/admin/{id} — retorna tag com mapa i18n")
        void deveBuscarPorIdAdmin() throws Exception {
            when(getTagByIdUseCase.execute(1L)).thenReturn(tag(1L, "Fantasia"));

            mockMvc.perform(get("/api/tags/admin/1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.value").value(1))
                    .andExpect(jsonPath("$.data.label['pt-BR']").value("Fantasia"));
        }

        @Test
        @DisplayName("GET /api/tags/admin/search — busca tags com mapa i18n")
        void deveBuscarAdmin() throws Exception {
            when(searchTagsUseCase.execute(eq("fan"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(tag(1L, "Fantasia"))));

            mockMvc.perform(get("/api/tags/admin/search").param("q", "fan"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content[0].label['pt-BR']").value("Fantasia"));
        }
    }
}
