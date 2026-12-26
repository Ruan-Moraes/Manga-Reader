package com.toonlira.application.publisher.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.publisher.port.PublisherRepositoryPort;
import com.toonlira.domain.publisher.entity.Publisher;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeletePublisherUseCase")
class DeletePublisherUseCaseTest {

    @Mock
    private PublisherRepositoryPort publisherRepository;

    @InjectMocks
    private DeletePublisherUseCase useCase;

    @Test
    @DisplayName("Exclui editora existente pelo id")
    void deletesExistingPublisher() {
        Publisher publisher = Publisher.builder().id(7L).name("Panini").slug("panini").build();
        when(publisherRepository.findById(7L)).thenReturn(Optional.of(publisher));

        useCase.execute(7L);

        verify(publisherRepository).deleteById(7L);
    }

    @Test
    @DisplayName("Lança 404 quando editora não existe")
    void throwsWhenPublisherNotFound() {
        when(publisherRepository.findById(88L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(88L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(publisherRepository, never()).deleteById(88L);
    }
}
