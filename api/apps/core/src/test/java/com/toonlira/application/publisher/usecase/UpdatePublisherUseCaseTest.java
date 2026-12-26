package com.toonlira.application.publisher.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.publisher.port.PublisherRepositoryPort;
import com.toonlira.application.publisher.usecase.CreatePublisherUseCase.AliasInput;
import com.toonlira.application.publisher.usecase.UpdatePublisherUseCase.UpdatePublisherInput;
import com.toonlira.domain.publisher.entity.Publisher;
import com.toonlira.domain.publisher.valueobject.PublisherAliasType;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdatePublisherUseCase")
class UpdatePublisherUseCaseTest {

    @Mock
    private PublisherRepositoryPort publisherRepository;

    @InjectMocks
    private UpdatePublisherUseCase useCase;

    @Test
    @DisplayName("Atualiza campos fornecidos, preserva slug e substitui aliases")
    void updatesProvidedFieldsAndReplacesAliases() {
        Publisher existing = Publisher.builder()
                .id(5L)
                .name("Shueisha")
                .slug("shueisha")
                .country("JP")
                .aliases(new ArrayList<>())
                .build();
        when(publisherRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(publisherRepository.save(any(Publisher.class))).thenAnswer(inv -> inv.getArgument(0));

        Publisher updated = useCase.execute(new UpdatePublisherInput(
                5L,
                "  Shueisha Inc.  ",
                "JP",
                "https://shueisha.co.jp",
                "https://cdn.toonlira.com/shueisha.png",
                "Editora japonesa",
                List.of(new AliasInput("集英社", PublisherAliasType.ORIGINAL))
        ));

        assertThat(updated.getName()).isEqualTo("Shueisha Inc.");
        assertThat(updated.getSlug()).isEqualTo("shueisha");
        assertThat(updated.getWebsite()).isEqualTo("https://shueisha.co.jp");
        assertThat(updated.getLogoUrl()).isEqualTo("https://cdn.toonlira.com/shueisha.png");
        assertThat(updated.getDescription()).isEqualTo("Editora japonesa");
        assertThat(updated.getAliases()).hasSize(1);
        verify(publisherRepository).save(existing);
    }

    @Test
    @DisplayName("Mantém nome anterior quando nome informado é vazio ou nulo")
    void preservesExistingNameWhenBlankOrNull() {
        Publisher existing = Publisher.builder()
                .id(6L)
                .name("Kodansha")
                .slug("kodansha")
                .country("JP")
                .aliases(new ArrayList<>())
                .build();
        when(publisherRepository.findById(6L)).thenReturn(Optional.of(existing));
        when(publisherRepository.save(any(Publisher.class))).thenAnswer(inv -> inv.getArgument(0));

        Publisher updated = useCase.execute(new UpdatePublisherInput(6L, "   ", "BR", null));

        assertThat(updated.getName()).isEqualTo("Kodansha");
        assertThat(updated.getCountry()).isEqualTo("BR");
    }

    @Test
    @DisplayName("Lança 404 quando editora não existe")
    void throwsWhenPublisherNotFound() {
        when(publisherRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(new UpdatePublisherInput(404L, "Nova", "JP", null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
