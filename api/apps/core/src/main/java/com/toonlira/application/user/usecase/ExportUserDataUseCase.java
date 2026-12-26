package com.toonlira.application.user.usecase;

import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.toonlira.domain.library.valueobject.ReadingListType;
import com.toonlira.domain.user.entity.activity.ActivityPayload;
import com.toonlira.domain.user.valueobject.AdultContentPreference;
import com.toonlira.domain.user.valueobject.VisibilitySetting;
import com.toonlira.shared.exception.ResourceNotFoundException;

/**
 * Exportação LGPD/GDPR dos dados pessoais e comportamentais do usuário (DT-71).
 * <p>
 * Opera em streaming JSON ({@link JsonGenerator}) com fatias paginadas
 * ({@link #DEFAULT_BATCH_SIZE} registros por lote) e transações PostgreSQL
 * curtas somente-leitura por fatia — evitando materializar coleções inteiras em
 * heap e jamais mantendo conexão HikariCP aberta durante leituras do MongoDB
 * ou escrita na rede.
 */
@Service
public class ExportUserDataUseCase {
    public static final int DEFAULT_BATCH_SIZE = 500;

    private static final Sort LIBRARY_SORT = Sort.by(Sort.Order.desc("savedAt"), Sort.Order.asc("id"));
    private static final Sort RECOMMENDATION_SORT = Sort.by(Sort.Order.asc("position"), Sort.Order.asc("id"));
    private static final Sort READING_PROGRESS_SORT = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"));
    private static final Sort VIEW_HISTORY_SORT = Sort.by(Sort.Order.desc("viewedAt"), Sort.Order.asc("id"));
    private static final Sort CHAPTER_READ_SORT = Sort.by(Sort.Order.desc("readAt"), Sort.Order.asc("id"));
    private static final Sort ACTIVITY_SORT = Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.asc("id"));
    private static final Sort BEHAVIOR_SORT = Sort.by(Sort.Order.asc("occurredAt"), Sort.Order.asc("id"));

    private final UserRepositoryPort userRepository;
    private final UserProfileSettingsResolver profileSettingsResolver;
    private final LibraryRepositoryPort libraryRepository;
    private final RecommendationRepositoryPort recommendationRepository;
    private final ReadingProgressRepositoryPort readingProgressRepository;
    private final ViewHistoryRepositoryPort viewHistoryRepository;
    private final UserChapterReadRepositoryPort chapterReadRepository;
    private final ActivityEventRepositoryPort activityEventRepository;
    private final BehaviorEventRepositoryPort behaviorEventRepository;
    private final ObjectMapper objectMapper;
    private final TransactionOperations readOnlyTx;

    @Autowired
    public ExportUserDataUseCase(
            UserRepositoryPort userRepository,
            UserProfileSettingsResolver profileSettingsResolver,
            LibraryRepositoryPort libraryRepository,
            RecommendationRepositoryPort recommendationRepository,
            ReadingProgressRepositoryPort readingProgressRepository,
            ViewHistoryRepositoryPort viewHistoryRepository,
            UserChapterReadRepositoryPort chapterReadRepository,
            ActivityEventRepositoryPort activityEventRepository,
            BehaviorEventRepositoryPort behaviorEventRepository,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager) {
        this(userRepository, profileSettingsResolver, libraryRepository, recommendationRepository,
                readingProgressRepository, viewHistoryRepository, chapterReadRepository,
                activityEventRepository, behaviorEventRepository, objectMapper,
                buildReadOnlyTemplate(transactionManager));
    }

    ExportUserDataUseCase(
            UserRepositoryPort userRepository,
            UserProfileSettingsResolver profileSettingsResolver,
            LibraryRepositoryPort libraryRepository,
            RecommendationRepositoryPort recommendationRepository,
            ReadingProgressRepositoryPort readingProgressRepository,
            ViewHistoryRepositoryPort viewHistoryRepository,
            UserChapterReadRepositoryPort chapterReadRepository,
            ActivityEventRepositoryPort activityEventRepository,
            BehaviorEventRepositoryPort behaviorEventRepository,
            ObjectMapper objectMapper,
            TransactionOperations readOnlyTx) {
        this.userRepository = userRepository;
        this.profileSettingsResolver = profileSettingsResolver;
        this.libraryRepository = libraryRepository;
        this.recommendationRepository = recommendationRepository;
        this.readingProgressRepository = readingProgressRepository;
        this.viewHistoryRepository = viewHistoryRepository;
        this.chapterReadRepository = chapterReadRepository;
        this.activityEventRepository = activityEventRepository;
        this.behaviorEventRepository = behaviorEventRepository;
        this.objectMapper = objectMapper;
        this.readOnlyTx = readOnlyTx;
    }

    private static TransactionOperations buildReadOnlyTemplate(PlatformTransactionManager transactionManager) {
        var template = new TransactionTemplate(transactionManager);
        template.setReadOnly(true);
        return template;
    }

    public record Account(UUID id, String name, String username, String email, LocalDateTime createdAt) {}
    public record Privacy(VisibilitySetting commentVisibility, VisibilitySetting viewHistoryVisibility,
            VisibilitySetting libraryVisibility, AdultContentPreference adultContentPreference,
            boolean behaviorAnalyticsEnabled) {}
    public record LibraryItem(String titleId, String name, String type, ReadingListType list,
            LocalDateTime savedAt) {}
    public record Recommendation(String titleId, String titleName, int position, LocalDateTime createdAt) {}
    public record ReadingProgressItem(String titleId, String chapterNumber, int currentPage, int totalPages,
            boolean completed, LocalDateTime updatedAt) {}
    public record ViewHistoryItem(String titleId, String titleName, LocalDateTime viewedAt) {}
    public record ChapterReadItem(String titleId, String chapterNumber, LocalDateTime readAt) {}
    public record ActivityItem(String id, String type, ActivityPayload payload, LocalDateTime occurredAt,
            boolean hidden) {}
    public record ExportData(Instant generatedAt, Account account, Privacy privacy, List<LibraryItem> library,
            List<Recommendation> recommendations, List<ReadingProgressItem> readingProgress,
            List<ViewHistoryItem> viewHistory, List<ChapterReadItem> chapterReads,
            List<ActivityItem> activities, List<BehaviorEvent> behaviorEvents) {}
    public record ExportHeader(UUID userId, Account account, Privacy privacy) {}

    /**
     * Valida existência do usuário e carrega cabeçalho (conta + privacidade) em
     * transação curta antes de iniciar o stream HTTP — garantindo resposta 404
     * limpa caso o usuário não exista.
     */
    public ExportHeader prepareHeader(UUID userId) {
        return inReadOnlyTx(() -> {
            var user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
            var settings = profileSettingsResolver.getOrDefault(user);
            return new ExportHeader(
                    userId,
                    new Account(user.getId(), user.getName(), user.getUsername(), user.getEmail(), user.getCreatedAt()),
                    new Privacy(settings.getCommentVisibility(), settings.getViewHistoryVisibility(),
                            settings.getLibraryVisibility(), settings.getAdultContentPreference(),
                            settings.isBehaviorAnalyticsEnabled()));
        });
    }

    public void writeExportStream(ExportHeader header, OutputStream outputStream) throws IOException {
        writeExportStream(header, outputStream, DEFAULT_BATCH_SIZE);
    }

    public void writeExportStream(ExportHeader header, OutputStream outputStream, int batchSize) throws IOException {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be positive");
        }
        UUID userId = header.userId();
        String userIdString = userId.toString();

        try (JsonGenerator generator = objectMapper.createGenerator(outputStream)) {
            generator.disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET);

            generator.writeStartObject();
            generator.writeFieldName("generatedAt");
            generator.writeObject(Instant.now());
            generator.writeFieldName("account");
            generator.writeObject(header.account());
            generator.writeFieldName("privacy");
            generator.writeObject(header.privacy());

            writeSlicedArray(generator, "library",
                    page -> inReadOnlyTx(() -> libraryRepository.sliceByUserId(
                            userId, PageRequest.of(page, batchSize, LIBRARY_SORT))),
                    item -> new LibraryItem(item.getTitleId(), item.getName(), item.getType(), item.getList(),
                            item.getSavedAt()));

            writeSlicedArray(generator, "recommendations",
                    page -> inReadOnlyTx(() -> recommendationRepository.sliceByUserIdOrderByPosition(
                            userId, PageRequest.of(page, batchSize, RECOMMENDATION_SORT))),
                    item -> new Recommendation(item.getTitleId(), item.getTitleName(), item.getPosition(),
                            item.getCreatedAt()));

            writeSlicedArray(generator, "readingProgress",
                    page -> readingProgressRepository.sliceByUserId(
                            userIdString, PageRequest.of(page, batchSize, READING_PROGRESS_SORT)),
                    item -> new ReadingProgressItem(item.getTitleId(), item.getChapterNumber(),
                            item.getCurrentPage(), item.getTotalPages(), item.isCompleted(), item.getUpdatedAt()));

            writeSlicedArray(generator, "viewHistory",
                    page -> viewHistoryRepository.sliceByUserId(
                            userIdString, PageRequest.of(page, batchSize, VIEW_HISTORY_SORT)),
                    item -> new ViewHistoryItem(item.getTitleId(), item.getTitleName(), item.getViewedAt()));

            writeSlicedArray(generator, "chapterReads",
                    page -> chapterReadRepository.sliceByUserId(
                            userIdString, PageRequest.of(page, batchSize, CHAPTER_READ_SORT)),
                    item -> new ChapterReadItem(item.getTitleId(), item.getChapterNumber(), item.getReadAt()));

            writeSlicedArray(generator, "activities",
                    page -> activityEventRepository.sliceByUserId(
                            userIdString, PageRequest.of(page, batchSize, ACTIVITY_SORT)),
                    item -> new ActivityItem(item.getId(), item.getType().name(), item.getPayload(),
                            item.getOccurredAt(), item.isHidden()));

            writeBehaviorEventsCursor(generator, userIdString, batchSize);

            generator.writeEndObject();
            generator.flush();
        }
    }

    private void writeBehaviorEventsCursor(JsonGenerator generator, String userIdString, int batchSize)
            throws IOException {
        generator.writeArrayFieldStart("behaviorEvents");
        Instant afterOccurredAt = null;
        String afterEventId = null;
        while (true) {
            List<BehaviorEvent> batch = behaviorEventRepository.findBatchByUserIdAfterCursor(
                    userIdString, afterOccurredAt, afterEventId, batchSize);
            if (batch.isEmpty()) {
                break;
            }
            for (BehaviorEvent event : batch) {
                generator.writeObject(event);
            }
            generator.flush();
            if (batch.size() < batchSize) {
                break;
            }
            BehaviorEvent last = batch.getLast();
            afterOccurredAt = last.occurredAt();
            afterEventId = last.eventId();
        }
        generator.writeEndArray();
    }

    private <S, T> void writeSlicedArray(
            JsonGenerator generator,
            String fieldName,
            IntFunction<Slice<S>> sliceLoader,
            Function<S, T> mapper) throws IOException {
        generator.writeArrayFieldStart(fieldName);
        int page = 0;
        Slice<S> slice;
        do {
            slice = sliceLoader.apply(page++);
            for (S item : slice.getContent()) {
                generator.writeObject(mapper.apply(item));
            }
            generator.flush();
        } while (slice.hasNext());
        generator.writeEndArray();
    }

    private <T> T inReadOnlyTx(Supplier<T> action) {
        return Objects.requireNonNull(readOnlyTx.execute(status -> action.get()));
    }
}
