package com.toonlira.presentation.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.user.usecase.ExportUserDataUseCase;
import com.toonlira.application.user.usecase.ExportUserDataUseCase.Account;
import com.toonlira.application.user.usecase.ExportUserDataUseCase.ExportHeader;
import com.toonlira.application.user.usecase.ExportUserDataUseCase.Privacy;
import com.toonlira.domain.user.valueobject.AdultContentPreference;
import com.toonlira.domain.user.valueobject.VisibilitySetting;
import com.toonlira.shared.exception.ResourceNotFoundException;
import com.toonlira.shared.web.PageableWebConfig;

@WebMvcTest(UserDataExportController.class)
@Import(PageableWebConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("UserDataExportController — Streaming JSON (DT-71)")
class UserDataExportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExportUserDataUseCase exportUserData;

    @MockitoBean
    private TokenPort tokenPort;

    @Test
    @DisplayName("GET /api/users/me/data-export deve fazer streaming do JSON com Content-Disposition de attachment")
    void deveFazerStreamingDoJsonComSucesso() throws Exception {
        UUID userId = UUID.randomUUID();
        var header = new ExportHeader(
                userId,
                new Account(userId, "Leitor", "leitor", "leitor@toonlira.com", LocalDateTime.of(2026, 1, 1, 0, 0)),
                new Privacy(VisibilitySetting.PUBLIC, VisibilitySetting.PRIVATE, VisibilitySetting.PUBLIC,
                        AdultContentPreference.BLUR, true));

        when(exportUserData.prepareHeader(userId)).thenReturn(header);
        doAnswer(inv -> {
            OutputStream out = inv.getArgument(1);
            out.write("{\"account\":{\"email\":\"leitor@toonlira.com\"},\"library\":[]}".getBytes(StandardCharsets.UTF_8));
            out.flush();
            return null;
        }).when(exportUserData).writeExportStream(eq(header), any(OutputStream.class));

        var auth = new UsernamePasswordAuthenticationToken(userId, null, List.of());

        MvcResult asyncResult = mockMvc.perform(get("/api/users/me/data-export").principal(auth))
                .andExpect(request().asyncStarted())
                .andReturn();

        MvcResult finalResult = mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=behavior-data-export.json"))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andReturn();

        assertThat(finalResult.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("\"leitor@toonlira.com\"");
    }

    @Test
    @DisplayName("GET /api/users/me/data-export deve retornar 404 sincronamente antes de iniciar stream quando usuário não existe")
    void deveRetornar404AntesDoStreamQuandoUsuarioInexistente() throws Exception {
        UUID userId = UUID.randomUUID();
        when(exportUserData.prepareHeader(userId))
                .thenThrow(new ResourceNotFoundException("User", "id", userId));

        var auth = new UsernamePasswordAuthenticationToken(userId, null, List.of());

        mockMvc.perform(get("/api/users/me/data-export").principal(auth))
                .andExpect(request().asyncNotStarted())
                .andExpect(status().isNotFound());
    }
}
