package com.toonlira.application.media.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.group.port.GroupRepositoryPort;
import com.toonlira.application.media.service.MediaUploadValidator;
import com.toonlira.application.shared.port.MediaStoragePort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.domain.media.valueobject.StoredMedia;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;
import com.toonlira.shared.exception.BusinessRuleException;

@ExtendWith(MockitoExtension.class)
@DisplayName("UploadMediaUseCase")
class UploadMediaUseCaseTest {

    @Mock
    private UserRepositoryPort userRepository;

    @Mock
    private GroupRepositoryPort groupRepository;

    @Mock
    private MediaStoragePort mediaStorage;

    private UploadMediaUseCase useCase;

    private static final byte[] PNG_BYTES = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01
    };

    @BeforeEach
    void setUp() {
        useCase = new UploadMediaUseCase(userRepository, groupRepository, new MediaUploadValidator(), mediaStorage);
    }

    @Test
    @DisplayName("Permite que MEMBER envie AVATAR e armazena via MediaStoragePort")
    void allowsMemberAvatarUpload() {
        UUID userId = UUID.randomUUID();
        User member = User.builder().id(userId).name("Leitor").email("l@t.com").passwordHash("h").role(UserRole.MEMBER).build();
        StoredMedia expected = new StoredMedia("avatars/" + userId + "/1.png", "http://localhost:9000/toonlira-media/avatars/" + userId + "/1.png", "image/png", PNG_BYTES.length);

        when(userRepository.findById(userId)).thenReturn(Optional.of(member));
        when(mediaStorage.store(eq(MediaScope.AVATAR), eq(userId), any(), eq("image/png"), eq("png"))).thenReturn(expected);

        StoredMedia result = useCase.execute(new UploadMediaUseCase.UploadMediaInput(userId, "AVATAR", PNG_BYTES, "image/png"));

        assertThat(result).isEqualTo(expected);
        verify(mediaStorage).store(MediaScope.AVATAR, userId, PNG_BYTES, "image/png", "png");
    }

    @Test
    @DisplayName("Bloqueia MEMBER em escopos editoriais (TITLE_COVER) com 403")
    void blocksMemberOnEditorialScope() {
        UUID userId = UUID.randomUUID();
        User member = User.builder().id(userId).name("Leitor").email("l@t.com").passwordHash("h").role(UserRole.MEMBER).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(member));

        assertThatThrownBy(() -> useCase.execute(
                new UploadMediaUseCase.UploadMediaInput(userId, "TITLE_COVER", PNG_BYTES, "image/png")
        ))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(ex -> assertThat(((BusinessRuleException) ex).getStatusCode()).isEqualTo(403));

        verifyNoInteractions(mediaStorage);
    }

    @Test
    @DisplayName("Bloqueia MEMBER sem vínculo de grupo em GROUP_MEDIA com 403")
    void blocksNonGroupMemberOnGroupMediaScope() {
        UUID userId = UUID.randomUUID();
        User member = User.builder().id(userId).name("Leitor").email("l@t.com").passwordHash("h").role(UserRole.MEMBER).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(member));
        when(groupRepository.existsActiveMemberByUserId(userId)).thenReturn(false);

        assertThatThrownBy(() -> useCase.execute(
                new UploadMediaUseCase.UploadMediaInput(userId, "GROUP_MEDIA", PNG_BYTES, "image/png")
        ))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(ex -> assertThat(((BusinessRuleException) ex).getStatusCode()).isEqualTo(403));

        verifyNoInteractions(mediaStorage);
    }

    @Test
    @DisplayName("Permite MEMBER ativo de grupo enviar GROUP_MEDIA")
    void allowsActiveGroupMemberOnGroupMediaScope() {
        UUID userId = UUID.randomUUID();
        User member = User.builder().id(userId).name("Tradutor").email("t@t.com").passwordHash("h").role(UserRole.MEMBER).build();
        StoredMedia expected = new StoredMedia("groups/media/" + userId + "/banner.png", "https://cdn/banner.png", "image/png", PNG_BYTES.length);

        when(userRepository.findById(userId)).thenReturn(Optional.of(member));
        when(groupRepository.existsActiveMemberByUserId(userId)).thenReturn(true);
        when(mediaStorage.store(eq(MediaScope.GROUP_MEDIA), eq(userId), any(), eq("image/png"), eq("png"))).thenReturn(expected);

        StoredMedia result = useCase.execute(new UploadMediaUseCase.UploadMediaInput(userId, "GROUP_MEDIA", PNG_BYTES, "image/png"));
        assertThat(result).isEqualTo(expected);
    }

    @Test
    @DisplayName("Permite ADMIN em escopos editoriais (CHAPTER_PAGE)")
    void allowsAdminOnEditorialScope() {
        UUID adminId = UUID.randomUUID();
        User admin = User.builder().id(adminId).name("Admin").email("a@t.com").passwordHash("h").role(UserRole.ADMIN).build();
        StoredMedia expected = new StoredMedia("chapters/pages/" + adminId + "/p1.png", "https://cdn/p1.png", "image/png", PNG_BYTES.length);

        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(mediaStorage.store(eq(MediaScope.CHAPTER_PAGE), eq(adminId), any(), eq("image/png"), eq("png"))).thenReturn(expected);

        StoredMedia result = useCase.execute(new UploadMediaUseCase.UploadMediaInput(adminId, "CHAPTER_PAGE", PNG_BYTES, "image/png"));
        assertThat(result.url()).isEqualTo("https://cdn/p1.png");
    }
}
