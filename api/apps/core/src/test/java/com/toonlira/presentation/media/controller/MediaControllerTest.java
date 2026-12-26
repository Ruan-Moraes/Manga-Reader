package com.toonlira.presentation.media.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.media.usecase.DeleteMediaUseCase;
import com.toonlira.application.media.usecase.UploadMediaUseCase;
import com.toonlira.domain.media.valueobject.StoredMedia;
import com.toonlira.shared.web.PageableWebConfig;

@WebMvcTest(MediaController.class)
@Import(PageableWebConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("MediaController")
class MediaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UploadMediaUseCase uploadMediaUseCase;

    @MockitoBean
    private DeleteMediaUseCase deleteMediaUseCase;

    @MockitoBean
    private TokenPort tokenPort;

    @Test
    @DisplayName("POST /api/media/upload retorna 201 com URL e metadados da mídia")
    void uploadReturns201() throws Exception {
        UUID userId = UUID.randomUUID();
        Authentication auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(userId);

        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", png);

        when(uploadMediaUseCase.execute(any())).thenReturn(new StoredMedia(
                "avatars/" + userId + "/test.png",
                "http://localhost:9000/toonlira-media/avatars/" + userId + "/test.png",
                "image/png",
                png.length
        ));

        mockMvc.perform(multipart("/api/media/upload")
                        .file(file)
                        .param("scope", "AVATAR")
                        .principal(auth))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.contentType").value("image/png"))
                .andExpect(jsonPath("$.data.url").value("http://localhost:9000/toonlira-media/avatars/" + userId + "/test.png"));
    }

    @Test
    @DisplayName("POST /api/media/upload rejeita arquivo vazio com 400")
    void uploadRejectsEmptyFile() throws Exception {
        MockMultipartFile empty = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);

        mockMvc.perform(multipart("/api/media/upload")
                        .file(empty)
                        .param("scope", "AVATAR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("DELETE /api/media remove mídia pelo key informado")
    void deleteMediaReturns204() throws Exception {
        UUID userId = UUID.randomUUID();
        Authentication auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(userId);
        String key = "users/avatars/" + userId + "/test.png";

        mockMvc.perform(delete("/api/media")
                        .param("key", key)
                        .principal(auth))
                .andExpect(status().isNoContent());

        verify(deleteMediaUseCase).execute(userId, key);
    }
}
