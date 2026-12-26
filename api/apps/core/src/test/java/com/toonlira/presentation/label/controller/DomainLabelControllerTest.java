package com.toonlira.presentation.label.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.label.usecase.GetDomainLabelsByTypeUseCase;
import com.toonlira.domain.label.entity.DomainLabel;
import com.toonlira.presentation.shared.mapper.LocalizedMappingHelper;
import com.toonlira.shared.domain.i18n.LocalizedString;

@WebMvcTest(DomainLabelController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("DomainLabelController")
class DomainLabelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenPort tokenPort;

    @MockitoBean
    private GetDomainLabelsByTypeUseCase getLabelsUseCase;

    @MockitoBean
    private LocalizedMappingHelper i18n;

    @Test
    @DisplayName("GET /api/labels?type=... — retorna labels resolvidos por locale")
    void deveListarPublico() throws Exception {
        DomainLabel label = DomainLabel.builder()
                .type("news_category")
                .value("RELEASES")
                .labelI18n(LocalizedString.of(Map.of("pt-BR", "Lançamentos", "en-US", "Releases")))
                .build();
        when(getLabelsUseCase.execute("news_category")).thenReturn(List.of(label));
        when(i18n.resolveOrSlug(any(), any())).thenReturn("Lançamentos");

        mockMvc.perform(get("/api/labels").param("type", "news_category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].value").value("RELEASES"))
                .andExpect(jsonPath("$.data[0].label").value("Lançamentos"));
    }

    @Test
    @DisplayName("GET /api/labels/admin?type=... — retorna mapa multilíngue completo")
    void deveListarAdmin() throws Exception {
        Map<String, String> map = Map.of("pt-BR", "Lançamentos", "en-US", "Releases");
        DomainLabel label = DomainLabel.builder()
                .type("news_category")
                .value("RELEASES")
                .labelI18n(LocalizedString.of(map))
                .build();
        when(getLabelsUseCase.execute("news_category")).thenReturn(List.of(label));
        when(i18n.toMap(any())).thenReturn(map);

        mockMvc.perform(get("/api/labels/admin").param("type", "news_category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].value").value("RELEASES"))
                .andExpect(jsonPath("$.data[0].labelI18n['en-US']").value("Releases"));
    }
}
