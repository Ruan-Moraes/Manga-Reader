package com.toonlira.application.author.usecase;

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

import com.toonlira.application.author.port.AuthorRepositoryPort;
import com.toonlira.domain.author.entity.Author;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeleteAuthorUseCase")
class DeleteAuthorUseCaseTest {

    @Mock
    private AuthorRepositoryPort authorRepository;

    @InjectMocks
    private DeleteAuthorUseCase useCase;

    @Test
    @DisplayName("Exclui autor existente pelo id")
    void deletesExistingAuthor() {
        Author author = Author.builder().id(10L).name("Kentaro Miura").slug("kentaro-miura").build();
        when(authorRepository.findById(10L)).thenReturn(Optional.of(author));

        useCase.execute(10L);

        verify(authorRepository).deleteById(10L);
    }

    @Test
    @DisplayName("Lança 404 quando autor não existe")
    void throwsWhenAuthorNotFound() {
        when(authorRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(authorRepository, never()).deleteById(99L);
    }
}
