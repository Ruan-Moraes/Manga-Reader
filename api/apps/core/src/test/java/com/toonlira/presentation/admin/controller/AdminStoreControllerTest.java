package com.toonlira.presentation.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.store.usecase.CreateStoreUseCase;
import com.toonlira.application.store.usecase.DeleteStoreUseCase;
import com.toonlira.application.store.usecase.GetStoreByIdUseCase;
import com.toonlira.application.store.usecase.ListAdminStoresUseCase;
import com.toonlira.application.store.usecase.UpdateStoreUseCase;
import com.toonlira.domain.store.entity.Store;
import com.toonlira.domain.store.valueobject.StoreStatus;
import com.toonlira.presentation.admin.dto.AdminStoreResponse;
import com.toonlira.presentation.admin.mapper.AdminStoreMapper;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.web.PageableWebConfig;

@WebMvcTest(AdminStoreController.class)
@Import(PageableWebConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("AdminStoreController")
class AdminStoreControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenPort tokenPort;

    @MockitoBean
    private ListAdminStoresUseCase listStores;

    @MockitoBean
    private GetStoreByIdUseCase getStore;

    @MockitoBean
    private CreateStoreUseCase createStore;

    @MockitoBean
    private UpdateStoreUseCase updateStore;

    @MockitoBean
    private DeleteStoreUseCase deleteStore;

    @MockitoBean
    private AdminStoreMapper mapper;

    private Store buildStore(UUID id) {
        return Store.builder()
                .id(id)
                .name(LocalizedString.of(Map.of("pt-BR", "Amazon")))
                .website("https://amazon.com.br")
                .status(StoreStatus.ACTIVE)
                .displayOrder(1)
                .build();
    }

    private AdminStoreResponse buildResponse(UUID id) {
        return new AdminStoreResponse(
                id.toString(),
                Map.of("pt-BR", "Amazon"),
                "https://amazon.com.br",
                null,
                null,
                "ACTIVE",
                1
        );
    }

    @Test
    @DisplayName("GET /api/admin/stores — deve listar lojas paginadas")
    void deveListar() throws Exception {
        UUID id = UUID.randomUUID();
        Store store = buildStore(id);
        when(listStores.execute(eq("Amazon"), eq(StoreStatus.ACTIVE), any()))
                .thenReturn(new PageImpl<>(List.of(store), PageRequest.of(0, 20), 1));
        when(mapper.toResponse(store)).thenReturn(buildResponse(id));

        mockMvc.perform(get("/api/admin/stores")
                        .param("search", "Amazon")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].name['pt-BR']").value("Amazon"));
    }

    @Test
    @DisplayName("GET /api/admin/stores/{id} — deve retornar detalhe da loja")
    void deveBuscarPorId() throws Exception {
        UUID id = UUID.randomUUID();
        Store store = buildStore(id);
        when(getStore.execute(id)).thenReturn(store);
        when(mapper.toResponse(store)).thenReturn(buildResponse(id));

        mockMvc.perform(get("/api/admin/stores/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id.toString()));
    }

    @Test
    @DisplayName("POST /api/admin/stores — deve criar loja e retornar 201")
    void deveCriar() throws Exception {
        UUID id = UUID.randomUUID();
        Store store = buildStore(id);
        when(createStore.execute(any(), any(), any(), any(), any(), eq(1))).thenReturn(store);
        when(mapper.toResponse(store)).thenReturn(buildResponse(id));

        mockMvc.perform(post("/api/admin/stores")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": {"pt-BR": "Amazon"},
                                  "website": "https://amazon.com.br",
                                  "status": "ACTIVE",
                                  "displayOrder": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("PUT /api/admin/stores/{id} — deve atualizar loja e retornar 200")
    void deveAtualizar() throws Exception {
        UUID id = UUID.randomUUID();
        Store store = buildStore(id);
        when(updateStore.execute(eq(id), any(), any(), any(), any(), any(), any())).thenReturn(store);
        when(mapper.toResponse(store)).thenReturn(buildResponse(id));

        mockMvc.perform(put("/api/admin/stores/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": {"pt-BR": "Amazon"},
                                  "website": "https://amazon.com.br",
                                  "status": "ACTIVE",
                                  "displayOrder": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id.toString()));
    }

    @Test
    @DisplayName("DELETE /api/admin/stores/{id} — deve excluir loja e retornar 204")
    void deveExcluir() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/api/admin/stores/{id}", id))
                .andExpect(status().isNoContent());

        verify(deleteStore).execute(id);
    }
}
