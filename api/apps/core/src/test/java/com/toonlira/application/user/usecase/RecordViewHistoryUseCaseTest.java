package com.toonlira.application.user.usecase;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.application.user.port.ViewHistoryRepositoryPort;
import com.toonlira.application.user.service.UserProfileSettingsResolver;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.entity.UserProfileSettings;
import com.toonlira.domain.user.entity.ViewHistory;
import com.toonlira.domain.user.valueobject.VisibilitySetting;

@ExtendWith(MockitoExtension.class)
@DisplayName("RecordViewHistoryUseCase")
class RecordViewHistoryUseCaseTest {

    @Mock
    private UserRepositoryPort userRepository;

    @Mock
    private ViewHistoryRepositoryPort viewHistoryRepository;

    @Mock
    private TitleRepositoryPort titleRepository;

    @Mock
    private com.toonlira.shared.application.i18n.LocaleResolutionService localeResolutionService;

    @Mock
    private UserProfileSettingsResolver profileSettingsResolver;

    @InjectMocks
    private RecordViewHistoryUseCase recordViewHistoryUseCase;

    private final UUID USER_ID = UUID.randomUUID();
    private final String TITLE_ID = "title-abc-123";

    private User buildUser(VisibilitySetting historyVis) {
        User user = User.builder()
                .id(USER_ID)
                .name("Ruan Silva")
                .email("ruan@email.com")
                .passwordHash("hash")
                .build();
        UserProfileSettings settings = UserProfileSettings.defaults(user);
        settings.setViewHistoryVisibility(historyVis);

        return user;
    }

    private User stubUser(VisibilitySetting historyVis) {
        User user = buildUser(historyVis);
        UserProfileSettings settings = UserProfileSettings.defaults(user);
        settings.setViewHistoryVisibility(historyVis);

        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(profileSettingsResolver.getOrDefault(user)).thenReturn(settings);

        return user;
    }

    @Test
    void skipsHistoryWritesForDeactivatedAccounts() {
        User user = buildUser(VisibilitySetting.PUBLIC);
        user.setDeactivated(true);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        recordViewHistoryUseCase.execute(USER_ID, TITLE_ID);

        verify(viewHistoryRepository, never()).save(any());
    }

    @Nested
    @DisplayName("Criação de nova entrada")
    class NovaEntrada {

        @Test
        @DisplayName("Deve criar nova entrada de histórico quando não existe")
        void deveCriarNovaEntrada() {
            stubUser(VisibilitySetting.PUBLIC);
            when(titleRepository.findById(TITLE_ID)).thenReturn(Optional.of(
                    Title.builder().id(TITLE_ID).name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Solo Leveling")).cover("cover.jpg").build()));
            when(localeResolutionService.resolve(any(com.toonlira.shared.domain.i18n.LocalizedString.class))).thenReturn("Solo Leveling");
            when(viewHistoryRepository.findByUserIdAndTitleId(USER_ID.toString(), TITLE_ID))
                    .thenReturn(Optional.empty());

            recordViewHistoryUseCase.execute(USER_ID, TITLE_ID);

            ArgumentCaptor<ViewHistory> captor = ArgumentCaptor.forClass(ViewHistory.class);
            verify(viewHistoryRepository).save(captor.capture());
            assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID.toString());
            assertThat(captor.getValue().getTitleId()).isEqualTo(TITLE_ID);
            assertThat(captor.getValue().getTitleName()).isEqualTo("Solo Leveling");
            assertThat(captor.getValue().getTitleCover()).isEqualTo("cover.jpg");
        }

        @Test
        @DisplayName("Deve recarregar (sem escrever de novo) quando a inserção perde a corrida (DuplicateKeyException)")
        void deveRecarregarQuandoDuplicateKey() {
            stubUser(VisibilitySetting.PUBLIC);
            when(titleRepository.findById(TITLE_ID)).thenReturn(Optional.of(
                    Title.builder().id(TITLE_ID).name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Solo Leveling")).build()));

            ViewHistory concurrentlyCreated = ViewHistory.builder()
                    .id("vh-concurrent")
                    .userId(USER_ID.toString())
                    .titleId(TITLE_ID)
                    .titleName("Solo Leveling")
                    .viewedAt(LocalDateTime.of(2025, 1, 1, 0, 0))
                    .build();

            when(viewHistoryRepository.findByUserIdAndTitleId(USER_ID.toString(), TITLE_ID))
                    .thenReturn(Optional.empty())
                    .thenReturn(Optional.of(concurrentlyCreated));
            when(viewHistoryRepository.save(org.mockito.ArgumentMatchers.argThat(vh -> vh.getId() == null)))
                    .thenThrow(new DuplicateKeyException("dup"));

            recordViewHistoryUseCase.execute(USER_ID, TITLE_ID);

            verify(viewHistoryRepository, times(2)).findByUserIdAndTitleId(USER_ID.toString(), TITLE_ID);
            verify(viewHistoryRepository, times(1)).save(any());
            assertThat(concurrentlyCreated.getViewedAt()).isEqualTo(LocalDateTime.of(2025, 1, 1, 0, 0));
        }

        @Test
        @DisplayName("Deve recarregar (sem escrever de novo) em WriteConflict transacional (DataIntegrityViolationException genérica)")
        void deveRecarregarQuandoWriteConflict() {
            stubUser(VisibilitySetting.PUBLIC);
            when(titleRepository.findById(TITLE_ID)).thenReturn(Optional.of(
                    Title.builder().id(TITLE_ID).name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Solo Leveling")).build()));

            ViewHistory concurrentlyCreated = ViewHistory.builder()
                    .id("vh-concurrent")
                    .userId(USER_ID.toString())
                    .titleId(TITLE_ID)
                    .titleName("Solo Leveling")
                    .viewedAt(LocalDateTime.of(2025, 1, 1, 0, 0))
                    .build();

            when(viewHistoryRepository.findByUserIdAndTitleId(USER_ID.toString(), TITLE_ID))
                    .thenReturn(Optional.empty())
                    .thenReturn(Optional.of(concurrentlyCreated));
            when(viewHistoryRepository.save(org.mockito.ArgumentMatchers.argThat(vh -> vh.getId() == null)))
                    .thenThrow(new org.springframework.dao.DataIntegrityViolationException("WriteConflict"));

            recordViewHistoryUseCase.execute(USER_ID, TITLE_ID);

            verify(viewHistoryRepository, times(2)).findByUserIdAndTitleId(USER_ID.toString(), TITLE_ID);
            verify(viewHistoryRepository, times(1)).save(any());
        }
    }

    @Nested
    @DisplayName("Atualização de entrada existente (upsert)")
    class Upsert {

        @Test
        @DisplayName("Deve atualizar viewedAt quando entrada já existe")
        void deveAtualizarViewedAtQuandoExiste() {
            stubUser(VisibilitySetting.PUBLIC);
            when(titleRepository.findById(TITLE_ID)).thenReturn(Optional.of(
                    Title.builder().id(TITLE_ID).name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Solo Leveling")).build()));

            ViewHistory existing = ViewHistory.builder()
                    .id("vh-existing")
                    .userId(USER_ID.toString())
                    .titleId(TITLE_ID)
                    .titleName("Solo Leveling")
                    .viewedAt(LocalDateTime.of(2025, 1, 1, 0, 0))
                    .build();
            when(viewHistoryRepository.findByUserIdAndTitleId(USER_ID.toString(), TITLE_ID))
                    .thenReturn(Optional.of(existing));

            recordViewHistoryUseCase.execute(USER_ID, TITLE_ID);

            verify(viewHistoryRepository).save(existing);
            assertThat(existing.getViewedAt()).isAfter(LocalDateTime.of(2025, 1, 1, 0, 0));
        }
    }

    @Nested
    @DisplayName("DO_NOT_TRACK")
    class DoNotTrack {

        @Test
        @DisplayName("Deve ignorar registro quando visibilidade é DO_NOT_TRACK")
        void deveIgnorarQuandoDoNotTrack() {
            stubUser(VisibilitySetting.DO_NOT_TRACK);

            recordViewHistoryUseCase.execute(USER_ID, TITLE_ID);

            verify(viewHistoryRepository, never()).save(any());
            verify(viewHistoryRepository, never()).findByUserIdAndTitleId(any(), any());
        }
    }
}
