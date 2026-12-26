package com.toonlira.application.group.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.group.port.GroupRepositoryPort;
import com.toonlira.application.group.usecase.admin.UpdateAdminGroupUseCase.UpdateAdminGroupInput;
import com.toonlira.domain.group.entity.Group;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateAdminGroupUseCase")
class UpdateAdminGroupUseCaseTest {

    @Mock
    private GroupRepositoryPort groupRepository;

    @InjectMocks
    private UpdateAdminGroupUseCase useCase;

    @Test
    @DisplayName("Atualiza metadados multilíngues e URLs de grupo via admin")
    void updatesGroupMetadata() {
        UUID groupId = UUID.randomUUID();
        Group existing = Group.builder()
                .id(groupId)
                .name(LocalizedString.of(Map.of("pt-BR", "Scan Antigo")))
                .description(LocalizedString.of(Map.of("pt-BR", "Descrição antiga")))
                .website("https://old.example.com")
                .build();
        when(groupRepository.findById(groupId)).thenReturn(Optional.of(existing));
        when(groupRepository.save(any(Group.class))).thenAnswer(inv -> inv.getArgument(0));

        Group saved = useCase.execute(new UpdateAdminGroupInput(
                groupId,
                Map.of("pt-BR", "Scan Novo", "en-US", "New Scan"),
                Map.of("pt-BR", "Descrição nova"),
                "https://cdn.toonlira.com/logo.webp",
                "https://cdn.toonlira.com/banner.webp",
                "https://new.example.com"
        ));

        assertThat(saved.getName().values().get("pt-BR")).isEqualTo("Scan Novo");
        assertThat(saved.getName().values().get("en-US")).isEqualTo("New Scan");
        assertThat(saved.getLogo()).isEqualTo("https://cdn.toonlira.com/logo.webp");
        assertThat(saved.getBanner()).isEqualTo("https://cdn.toonlira.com/banner.webp");
        assertThat(saved.getWebsite()).isEqualTo("https://new.example.com");
        verify(groupRepository).save(existing);
    }

    @Test
    @DisplayName("Lança 404 quando grupo não existe")
    void throwsWhenGroupNotFound() {
        UUID missingId = UUID.randomUUID();
        when(groupRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(new UpdateAdminGroupInput(missingId, null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
