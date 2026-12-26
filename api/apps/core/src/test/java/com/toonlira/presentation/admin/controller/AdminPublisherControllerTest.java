package com.toonlira.presentation.admin.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.publisher.usecase.CreatePublisherUseCase;
import com.toonlira.application.publisher.usecase.DeletePublisherUseCase;
import com.toonlira.application.publisher.usecase.UpdatePublisherUseCase;
import com.toonlira.domain.publisher.entity.Publisher;

@WebMvcTest(AdminPublisherController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("AdminPublisherController")
class AdminPublisherControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenPort tokenPort;

    @MockitoBean
    private CreatePublisherUseCase createPublisherUseCase;

    @MockitoBean
    private UpdatePublisherUseCase updatePublisherUseCase;

    @MockitoBean
    private DeletePublisherUseCase deletePublisherUseCase;

    private Publisher buildPublisher() {
        return Publisher.builder()
                .id(1L)
                .name("Shueisha")
                .slug("shueisha")
                .country("JP")
                .build();
    }

    @Test
    @DisplayName("POST /api/admin/publishers — deve retornar 201")
    void deveCriar() throws Exception {
        when(createPublisherUseCase.execute(any())).thenReturn(buildPublisher());

        mockMvc.perform(post("/api/admin/publishers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Shueisha\", \"country\": \"JP\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("shueisha"));
    }

    @Test
    @DisplayName("POST /api/admin/publishers — deve retornar 400 quando nome em branco")
    void deveValidarNomeObrigatorio() throws Exception {
        mockMvc.perform(post("/api/admin/publishers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/admin/publishers/{id} — deve retornar 200")
    void deveAtualizar() throws Exception {
        when(updatePublisherUseCase.execute(any())).thenReturn(buildPublisher());

        mockMvc.perform(put("/api/admin/publishers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Shueisha\", \"country\": \"JP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    @DisplayName("DELETE /api/admin/publishers/{id} — deve retornar 204")
    void deveExcluir() throws Exception {
        mockMvc.perform(delete("/api/admin/publishers/1"))
                .andExpect(status().isNoContent());

        verify(deletePublisherUseCase).execute(eq(1L));
    }
}
