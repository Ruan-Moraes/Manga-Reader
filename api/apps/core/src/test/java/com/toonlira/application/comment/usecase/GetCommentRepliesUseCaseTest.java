package com.toonlira.application.comment.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.toonlira.application.comment.port.CommentRepositoryPort;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetCommentRepliesUseCase (DT-50)")
class GetCommentRepliesUseCaseTest {

    @Mock
    private CommentRepositoryPort commentRepository;

    @InjectMocks
    private GetCommentRepliesUseCase useCase;

    @Test
    @DisplayName("Deve retornar página de respostas filhas quando comentário pai existe")
    void deveRetornarRespostasFilhas() {
        Pageable pageable = PageRequest.of(0, 10);
        Comment parent = Comment.builder().id("c-parent").build();
        Comment child = Comment.builder().id("c-child").parentCommentId("c-parent").textContent("Filho").build();

        when(commentRepository.findById("c-parent")).thenReturn(Optional.of(parent));
        when(commentRepository.findByParentCommentId("c-parent", pageable))
                .thenReturn(new PageImpl<>(List.of(child), pageable, 1));
        when(commentRepository.countByParentCommentIdIn(List.of("c-child")))
                .thenReturn(Map.of("c-child", 3L));

        Page<Comment> result = useCase.execute("c-parent", pageable);
        Map<String, Long> counts = useCase.countRepliesByParentIds(List.of("c-child"));

        assertThat(result.getContent()).containsExactly(child);
        assertThat(counts).containsEntry("c-child", 3L);
    }

    @Test
    @DisplayName("Deve lançar 404 quando comentário pai não existe")
    void deveLancar404QuandoPaiNaoExiste() {
        when(commentRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute("missing", PageRequest.of(0, 10)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
