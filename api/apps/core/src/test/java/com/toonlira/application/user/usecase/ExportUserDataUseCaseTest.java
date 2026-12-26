package com.toonlira.application.user.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.toonlira.application.analytics.port.BehaviorEventRepositoryPort;
import com.toonlira.application.library.port.LibraryRepositoryPort;
import com.toonlira.application.user.port.ActivityEventRepositoryPort;
import com.toonlira.application.user.port.ReadingProgressRepositoryPort;
import com.toonlira.application.user.port.RecommendationRepositoryPort;
import com.toonlira.application.user.port.UserChapterReadRepositoryPort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.application.user.port.ViewHistoryRepositoryPort;
import com.toonlira.application.user.service.UserProfileSettingsResolver;
import com.toonlira.domain.analytics.entity.BehaviorEvent;
import com.toonlira.domain.analytics.entity.BehaviorEventType;
import com.toonlira.domain.analytics.entity.BehaviorPlatform;
import com.toonlira.domain.library.entity.SavedManga;
import com.toonlira.domain.library.valueobject.ReadingListType;
import com.toonlira.domain.user.entity.ActivityEvent;
import com.toonlira.domain.user.entity.ActivityEventType;
import com.toonlira.domain.user.entity.ReadingProgress;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.entity.UserChapterRead;
import com.toonlira.domain.user.entity.UserProfileSettings;
import com.toonlira.domain.user.entity.UserRecommendation;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExportUserDataUseCase — Streaming JSON paginado (DT-71)")
class ExportUserDataUseCaseTest {

    @Mock
    private UserRepositoryPort userRepository;
    @Mock
    private UserProfileSettingsResolver profileSettingsResolver;
    @Mock
    private LibraryRepositoryPort libraryRepository;
    @Mock
    private RecommendationRepositoryPort recommendationRepository;
    @Mock
    private ReadingProgressRepositoryPort readingProgressRepository;
    @Mock
    private ViewHistoryRepositoryPort viewHistoryRepository;
    @Mock
    private UserChapterReadRepositoryPort chapterReadRepository;
    @Mock
    private ActivityEventRepositoryPort activityEventRepository;
    @Mock
    private BehaviorEventRepositoryPort behaviorEventRepository;

    private final AtomicBoolean postgresTxActive = new AtomicBoolean(false);
    private final AtomicInteger postgresTxCount = new AtomicInteger(0);
    private ObjectMapper objectMapper;
    private ExportUserDataUseCase useCase;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        TransactionOperations trackingTx = new TransactionOperations() {
            @Override
            public <T> T execute(TransactionCallback<T> action) throws TransactionException {
                assertThat(postgresTxActive.compareAndSet(false, true))
                        .as("Não deve haver transação PostgreSQL aninhada")
                        .isTrue();
                postgresTxCount.incrementAndGet();
                try {
                    return action.doInTransaction(new SimpleTransactionStatus());
                } finally {
                    postgresTxActive.set(false);
                }
            }
        };

        useCase = new ExportUserDataUseCase(
                userRepository,
                profileSettingsResolver,
                libraryRepository,
                recommendationRepository,
                readingProgressRepository,
                viewHistoryRepository,
                chapterReadRepository,
                activityEventRepository,
                behaviorEventRepository,
                objectMapper,
                trackingTx);
    }

    @Test
    @DisplayName("prepareHeader deve lançar ResourceNotFoundException antes de abrir stream quando usuário não existe")
    void deveLancar404QuandoUsuarioNaoExiste() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.prepareHeader(userId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(postgresTxActive.get()).isFalse();
    }

    @Test
    @DisplayName("writeExportStream deve exportar >5.000 itens em fatias de 500 sem manter transação Postgres aberta no Mongo")
    void deveExportarAltoVolumeEmStreamingSemTransacaoLonga() throws Exception {
        UUID userId = UUID.randomUUID();
        String userIdStr = userId.toString();
        User user = User.builder()
                .id(userId)
                .name("Leitor Toonlira")
                .username("leitor")
                .email("leitor@toonlira.com")
                .createdAt(LocalDateTime.of(2026, 1, 15, 10, 30))
                .build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(profileSettingsResolver.getOrDefault(user)).thenReturn(UserProfileSettings.defaults(user));

        List<SavedManga> allLibrary = IntStream.range(0, 1250)
                .mapToObj(i -> SavedManga.builder()
                        .id(UUID.randomUUID())
                        .user(user)
                        .titleId("title-" + i)
                        .name("Obra " + i)
                        .type("Manhwa")
                        .list(ReadingListType.LENDO)
                        .savedAt(LocalDateTime.of(2026, 2, 1, 12, 0))
                        .build())
                .toList();

        List<UserRecommendation> allRecs = List.of(
                UserRecommendation.builder()
                        .id(UUID.randomUUID())
                        .user(user)
                        .titleId("title-1")
                        .titleName("Obra 1")
                        .position(1)
                        .createdAt(LocalDateTime.of(2026, 2, 2, 12, 0))
                        .build());

        List<ReadingProgress> allProgress = List.of(
                ReadingProgress.builder()
                        .id("rp-1")
                        .userId(userIdStr)
                        .titleId("title-1")
                        .chapterNumber("10")
                        .currentPage(5)
                        .totalPages(20)
                        .completed(false)
                        .updatedAt(LocalDateTime.of(2026, 3, 1, 15, 0))
                        .build());

        List<UserChapterRead> allChapterReads = List.of(
                UserChapterRead.builder()
                        .id("cr-1")
                        .userId(userIdStr)
                        .titleId("title-1")
                        .chapterNumber("9")
                        .readAt(LocalDateTime.of(2026, 3, 1, 14, 0))
                        .build());

        List<ActivityEvent> allActivities = List.of(
                ActivityEvent.builder()
                        .id("act-1")
                        .userId(userIdStr)
                        .type(ActivityEventType.CHAPTER_READ)
                        .occurredAt(LocalDateTime.of(2026, 3, 1, 14, 0))
                        .hidden(false)
                        .build());

        Instant baseInstant = Instant.parse("2026-03-01T10:00:00Z");
        List<BehaviorEvent> allBehaviors = new ArrayList<>(4100);
        for (int i = 0; i < 4100; i++) {
            allBehaviors.add(new BehaviorEvent(
                    "evt-" + i,
                    1,
                    BehaviorEventType.TITLE_VIEW_QUALIFIED,
                    userIdStr,
                    "sess-1",
                    baseInstant.plusSeconds(i),
                    baseInstant.plusSeconds(i + 1),
                    baseInstant.plusSeconds(86400),
                    BehaviorPlatform.WEB,
                    "1.0.0",
                    "catalog",
                    "title-" + (i % 50),
                    null,
                    4200L,
                    null,
                    null,
                    null,
                    "dedupe-" + i));
        }

        when(libraryRepository.sliceByUserId(eq(userId), any(Pageable.class)))
                .thenAnswer(inv -> {
                    assertThat(postgresTxActive.get()).isTrue();
                    return sliceOf(allLibrary, inv.getArgument(1));
                });

        when(recommendationRepository.sliceByUserIdOrderByPosition(eq(userId), any(Pageable.class)))
                .thenAnswer(inv -> {
                    assertThat(postgresTxActive.get()).isTrue();
                    return sliceOf(allRecs, inv.getArgument(1));
                });

        when(readingProgressRepository.sliceByUserId(eq(userIdStr), any(Pageable.class)))
                .thenAnswer(inv -> {
                    assertThat(postgresTxActive.get())
                            .as("Nenhuma transação Postgres deve estar aberta durante leitura do MongoDB")
                            .isFalse();
                    return sliceOf(allProgress, inv.getArgument(1));
                });

        when(viewHistoryRepository.sliceByUserId(eq(userIdStr), any(Pageable.class)))
                .thenAnswer(inv -> {
                    assertThat(postgresTxActive.get()).isFalse();
                    return sliceOf(List.of(), inv.getArgument(1));
                });

        when(chapterReadRepository.sliceByUserId(eq(userIdStr), any(Pageable.class)))
                .thenAnswer(inv -> {
                    assertThat(postgresTxActive.get()).isFalse();
                    return sliceOf(allChapterReads, inv.getArgument(1));
                });

        when(activityEventRepository.sliceByUserId(eq(userIdStr), any(Pageable.class)))
                .thenAnswer(inv -> {
                    assertThat(postgresTxActive.get()).isFalse();
                    return sliceOf(allActivities, inv.getArgument(1));
                });

        when(behaviorEventRepository.findBatchByUserIdAfterCursor(eq(userIdStr), any(), any(), any(Integer.class)))
                .thenAnswer(inv -> {
                    assertThat(postgresTxActive.get()).isFalse();
                    Instant afterOccurredAt = inv.getArgument(1);
                    String afterEventId = inv.getArgument(2);
                    int limit = inv.getArgument(3);
                    return allBehaviors.stream()
                            .filter(e -> afterOccurredAt == null
                                    || e.occurredAt().isAfter(afterOccurredAt)
                                    || (e.occurredAt().equals(afterOccurredAt) && e.eventId().compareTo(afterEventId) > 0))
                            .limit(limit)
                            .toList();
                });

        var header = useCase.prepareHeader(userId);
        var out = new ByteArrayOutputStream();
        useCase.writeExportStream(header, out);

        var parsed = objectMapper.readValue(out.toByteArray(), ExportUserDataUseCase.ExportData.class);
        assertThat(parsed.generatedAt()).isNotNull();
        assertThat(parsed.account().id()).isEqualTo(userId);
        assertThat(parsed.account().email()).isEqualTo("leitor@toonlira.com");
        assertThat(parsed.privacy()).isNotNull();
        assertThat(parsed.library()).hasSize(1250);
        assertThat(parsed.recommendations()).hasSize(1);
        assertThat(parsed.readingProgress()).hasSize(1);
        assertThat(parsed.viewHistory()).isEmpty();
        assertThat(parsed.chapterReads()).hasSize(1);
        assertThat(parsed.activities()).hasSize(1);
        assertThat(parsed.behaviorEvents()).hasSize(4100);
        assertThat(parsed.behaviorEvents().getFirst().eventId()).isEqualTo("evt-0");
        assertThat(parsed.behaviorEvents().getLast().eventId()).isEqualTo("evt-4099");

        // 1 (header) + 3 (library: 500 + 500 + 250) + 1 (recommendations: 1) = 5 transações curtas independentes
        assertThat(postgresTxCount.get()).isEqualTo(5);
        assertThat(postgresTxActive.get()).isFalse();
    }

    private static <T> Slice<T> sliceOf(List<T> source, Pageable pageable) {
        int start = (int) pageable.getOffset();
        if (start >= source.size()) {
            return new SliceImpl<>(List.of(), pageable, false);
        }
        int end = Math.min(start + pageable.getPageSize(), source.size());
        boolean hasNext = end < source.size();
        return new SliceImpl<>(source.subList(start, end), pageable, hasNext);
    }
}
