package com.toonlira.infrastructure.persistence.mongo.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.bson.Document;
import org.bson.types.ObjectId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.manga.port.TitleRepositoryPort.TitleFilters;
import com.toonlira.domain.category.valueobject.SortCriteria;
import com.toonlira.shared.domain.i18n.LocalizedString;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.infrastructure.persistence.mongo.MongoTestContainerConfig;

@DataMongoTest
@ActiveProfiles("test")
@Import({TitleRepositoryAdapter.class, MongoTestContainerConfig.class})
@DisplayName("TitleRepositoryAdapter — Integração MongoDB")
@Tag("testcontainers")
class TitleRepositoryAdapterTest {
    @Autowired
    private TitleRepositoryPort titleRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    private Title naruto;
    private Title onePiece;
    private Title deathNote;

    @BeforeEach
    void setUp() {
        mongoTemplate.dropCollection(Title.class);

        naruto = mongoTemplate.save(Title.builder()
                .name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Naruto"))
                .type("manga")
                .genres(List.of("Action", "Adventure"))
                .author("Masashi Kishimoto")
                .createdAt(LocalDateTime.of(2024, 1, 1, 0, 0))
                .updatedAt(LocalDateTime.of(2024, 1, 1, 0, 0))
                .build());

        onePiece = mongoTemplate.save(Title.builder()
                .name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("One Piece"))
                .type("manga")
                .genres(List.of("Action", "Adventure", "Comedy"))
                .author("Eiichiro Oda")
                .createdAt(LocalDateTime.of(2024, 2, 1, 0, 0))
                .updatedAt(LocalDateTime.of(2024, 2, 1, 0, 0))
                .build());

        deathNote = mongoTemplate.save(Title.builder()
                .name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Death Note"))
                .type("manga")
                .genres(List.of("Mystery", "Thriller"))
                .author("Tsugumi Ohba")
                .createdAt(LocalDateTime.of(2024, 3, 1, 0, 0))
                .updatedAt(LocalDateTime.of(2024, 3, 1, 0, 0))
                .build());
    }

    @Nested
    @DisplayName("findByFilters com paginação")
    class FilterPage {
        private final TitleFilters noFilters = new TitleFilters(null, null, null, null);
        private final List<Locale> locales = List.of(Locale.US, Locale.forLanguageTag("pt-BR"));

        @ParameterizedTest
        @CsvSource({
                "MOST_READ, One Piece, Naruto, Death Note",
                "ASCENSION, Death Note, Naruto, One Piece",
                "MOST_RECENT, Death Note, One Piece, Naruto",
                "MOST_RATED, Naruto, One Piece, Death Note",
                "ALPHABETICAL, One Piece, Death Note, Naruto"
        })
        void ordersUsingLegacyValuesAndPaginates(
                SortCriteria sort, String first, String second, String third) {
            naruto.setPopularity("900 views");
            onePiece.setPopularity("1,250.5");
            deathNote.setPopularity("2..4");
            naruto.setName(LocalizedString.of(Map.of("pt-BR", "Naruto", "en-US", "zulu")));
            onePiece.setName(LocalizedString.of(Map.of("pt-BR", "One Piece", "en-US", "alpha")));
            mongoTemplate.save(naruto);
            mongoTemplate.save(onePiece);
            mongoTemplate.save(deathNote);
            mongoTemplate.dropCollection("reviews_aggregate");
            var reviews = mongoTemplate.getCollection("reviews_aggregate");
            reviews.insertOne(new Document("_id", new ObjectId(naruto.getId())).append("ratingAverage", 4.5));
            reviews.insertOne(new Document("_id", new ObjectId(onePiece.getId())).append("ratingAverage", 3.0));

            var pageOne = titleRepository.findByFilters(noFilters, sort, 0, locales, PageRequest.of(0, 2));
            var pageTwo = titleRepository.findByFilters(noFilters, sort, 0, locales, PageRequest.of(1, 2));
            var beyond = titleRepository.findByFilters(noFilters, sort, 0, locales, PageRequest.of(2, 2));

            assertThat(pageOne.getContent()).extracting(t -> t.getName().resolve(Locale.forLanguageTag("pt-BR")))
                    .containsExactly(first, second);
            assertThat(pageTwo.getContent()).extracting(t -> t.getName().resolve(Locale.forLanguageTag("pt-BR")))
                    .containsExactly(third);
            assertThat(beyond.getContent()).isEmpty();
            assertThat(beyond.getTotalElements()).isEqualTo(3);
        }

        @Test
        void combinesFiltersAndMatchesObjectIds() {
            naruto.setStatus("ONGOING");
            onePiece.setStatus("ONGOING");
            onePiece.setAdult(true);
            mongoTemplate.save(naruto);
            mongoTemplate.save(onePiece);

            var filters = new TitleFilters(List.of("Action", "Adventure"), "ongoing", false,
                    List.of(naruto.getId(), onePiece.getId(), deathNote.getId()));
            var result = titleRepository.findByFilters(filters, null, 0, locales, PageRequest.of(0, 5));

            assertThat(result.getContent()).extracting(Title::getId).containsExactly(naruto.getId());
            assertThat(result.getTotalElements()).isEqualTo(1);
        }

        @Test
        void randomOrderIsRepeatableWithoutOverlappingPages() {
            for (int index = 0; index < 20; index++) {
                mongoTemplate.save(Title.builder().build());
            }
            var first = titleRepository.findByFilters(noFilters, SortCriteria.RANDOM, 42, locales, PageRequest.of(0, 12));
            var second = titleRepository.findByFilters(noFilters, SortCriteria.RANDOM, 42, locales, PageRequest.of(1, 12));
            var repeat = titleRepository.findByFilters(noFilters, SortCriteria.RANDOM, 42, locales, PageRequest.of(0, 12));
            var differentSeed = titleRepository.findByFilters(noFilters, SortCriteria.RANDOM, 43, locales, PageRequest.of(0, 12));

            var firstIds = first.getContent().stream().map(Title::getId).toList();
            assertThat(second.getContent()).extracting(Title::getId).hasSize(11).doesNotContainAnyElementsOf(firstIds);
            assertThat(repeat.getContent()).extracting(Title::getId).containsExactlyElementsOf(firstIds);
            assertThat(differentSeed.getContent().stream().map(Title::getId).toList()).isNotEqualTo(firstIds);
        }
    }

    @Nested
    @DisplayName("findAll")
    class FindAll {
        @Test
        @DisplayName("Deve retornar todos os títulos")
        void deveRetornarTodosTitulos() {
            var result = titleRepository.findAll();

            assertThat(result).hasSize(3);
        }

        @Test
        @DisplayName("Deve retornar página de títulos")
        void deveRetornarPaginaDeTitulos() {
            var page = titleRepository.findAll(PageRequest.of(0, 2));

            assertThat(page.getContent()).hasSize(2);
            assertThat(page.getTotalElements()).isEqualTo(3);
            assertThat(page.getTotalPages()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("findById")
    class FindById {
        @Test
        @DisplayName("Deve retornar título quando ID existe")
        void deveRetornarTituloQuandoIdExiste() {
            var result = titleRepository.findById(naruto.getId());

            assertThat(result).isPresent();
            assertThat(result.get().getName().resolve(java.util.Locale.forLanguageTag("pt-BR"))).isEqualTo("Naruto");
        }

        @Test
        @DisplayName("Deve retornar empty quando ID não existe")
        void deveRetornarEmptyQuandoIdNaoExiste() {
            var result = titleRepository.findById("id-inexistente");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("findByGenresContaining")
    class FindByGenresContaining {
        @Test
        @DisplayName("Deve retornar página de títulos por gênero")
        void deveRetornarPaginaPorGenero() {
            var page = titleRepository.findByGenresContaining("Action", PageRequest.of(0, 1));

            assertThat(page.getContent()).hasSize(1);
            assertThat(page.getTotalElements()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("searchByName")
    class SearchByName {
        @Test
        @DisplayName("Deve buscar por nome case-insensitive")
        void deveBuscarPorNomeCaseInsensitive() {
            var result = titleRepository.searchByName("naruto");

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName().resolve(java.util.Locale.forLanguageTag("pt-BR"))).isEqualTo("Naruto");
        }

        @Test
        @DisplayName("Deve buscar por nome parcial paginado")
        void deveBuscarPorNomeParcialPaginado() {
            var page = titleRepository.searchByName("note", PageRequest.of(0, 10));

            assertThat(page.getContent()).hasSize(1);
            assertThat(page.getContent().get(0).getName().resolve(java.util.Locale.forLanguageTag("pt-BR"))).isEqualTo("Death Note");
        }

        @Test
        @DisplayName("Deve retornar vazio para nome inexistente")
        void deveRetornarVazioParaNomeInexistente() {
            var result = titleRepository.searchByName("Dragon Ball");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("findByGenresContainingAll")
    class FindByGenresContainingAll {
        @Test
        @DisplayName("Deve retornar títulos que contêm todos os gêneros")
        void deveRetornarTitulosComTodosGeneros() {
            var result = titleRepository.findByGenresContainingAll(List.of("Action", "Comedy"));

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getName().resolve(java.util.Locale.forLanguageTag("pt-BR"))).isEqualTo("One Piece");
        }

        @Test
        @DisplayName("Deve retornar página com todos os gêneros")
        void deveRetornarPaginaComTodosGeneros() {
            var page = titleRepository.findByGenresContainingAll(
                    List.of("Action", "Adventure"), PageRequest.of(0, 10));

            assertThat(page.getContent()).hasSize(2);
            assertThat(page.getTotalElements()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("save")
    class Save {
        @Test
        @DisplayName("Deve persistir novo título e gerar ID")
        void devePersistirNovoTitulo() {
            var newTitle = Title.builder()
                    .name(com.toonlira.shared.domain.i18n.LocalizedString.ofDefault("Bleach"))
                    .type("manga")
                    .genres(List.of("Action", "Supernatural"))
                    .author("Tite Kubo")
                    .createdAt(LocalDateTime.now())
                    .build();

            var saved = titleRepository.save(newTitle);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getName().resolve(java.util.Locale.forLanguageTag("pt-BR"))).isEqualTo("Bleach");
        }

        @Test
        @DisplayName("Deve atualizar título existente")
        void deveAtualizarTituloExistente() {
            naruto.setPopularity("4200");

            titleRepository.save(naruto);

            var updated = titleRepository.findById(naruto.getId());

            assertThat(updated).isPresent();

            assertThat(updated.get().getPopularity()).isEqualTo("4200");
        }
    }

    @Nested
    @DisplayName("deleteById")
    class DeleteById {
        @Test
        @DisplayName("Deve remover o título")
        void deveRemoverTitulo() {
            titleRepository.deleteById(naruto.getId());

            assertThat(titleRepository.findById(naruto.getId())).isEmpty();
            assertThat(titleRepository.findAll()).hasSize(2);
        }
    }
}
