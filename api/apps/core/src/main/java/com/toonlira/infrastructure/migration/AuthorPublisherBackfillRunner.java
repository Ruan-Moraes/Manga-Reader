package com.toonlira.infrastructure.migration;

import java.util.HashMap;
import java.util.Map;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import com.toonlira.domain.author.entity.Author;
import com.toonlira.domain.author.entity.TitleAuthor;
import com.toonlira.domain.author.valueobject.AuthorRole;
import com.toonlira.domain.publisher.entity.Publisher;
import com.toonlira.domain.publisher.entity.TitlePublisher;
import com.toonlira.infrastructure.persistence.postgres.repository.AuthorJpaRepository;
import com.toonlira.infrastructure.persistence.postgres.repository.PublisherJpaRepository;
import com.toonlira.infrastructure.persistence.postgres.repository.TitleAuthorJpaRepository;
import com.toonlira.infrastructure.persistence.postgres.repository.TitlePublisherJpaRepository;
import com.toonlira.shared.domain.Slugs;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Backfill manual (profile {@code migration}): lê documentos BSON brutos de
 * {@code titles} que ainda possuam campos legados {@code author}/{@code artist}/
 * {@code publisher} e garante as junções canônicas no PostgreSQL (DT-52).
 */
@Slf4j
@Component
@Profile("migration")
@RequiredArgsConstructor
public class AuthorPublisherBackfillRunner implements ApplicationRunner {
    private final MongoTemplate mongoTemplate;
    private final AuthorJpaRepository authorRepository;
    private final PublisherJpaRepository publisherRepository;
    private final TitleAuthorJpaRepository titleAuthorRepository;
    private final TitlePublisherJpaRepository titlePublisherRepository;

    private final Map<String, Author> authorCache = new HashMap<>();
    private final Map<String, Publisher> publisherCache = new HashMap<>();

    @Override
    public void run(ApplicationArguments args) {
        log.info("AuthorPublisherBackfill: iniciando varredura BSON de titles");

        long titlesSeen = 0;
        for (Document doc : mongoTemplate.getCollection("titles").find()) {
            processDocument(doc);
            titlesSeen++;
        }

        log.info("AuthorPublisherBackfill: concluído. {} titles processados, {} autores, {} editoras.",
                titlesSeen, authorRepository.count(), publisherRepository.count());
    }

    private void processDocument(Document doc) {
        Object rawId = doc.get("_id");
        String titleId = rawId instanceof ObjectId oid ? oid.toHexString() : (rawId != null ? String.valueOf(rawId) : null);
        if (titleId == null || titleId.isBlank()) {
            return;
        }

        linkAuthor(titleId, doc.getString("author"), AuthorRole.AUTHOR);
        linkAuthor(titleId, doc.getString("artist"), AuthorRole.ARTIST);
        linkPublisher(titleId, doc.getString("publisher"));
    }

    private void linkAuthor(String titleId, String rawName, AuthorRole role) {
        String name = normalize(rawName);
        if (name == null) {
            return;
        }

        Author author = resolveAuthor(name);

        if (!titleAuthorRepository.existsByTitleIdAndAuthorIdAndRole(titleId, author.getId(), role)) {
            titleAuthorRepository.save(TitleAuthor.builder()
                    .titleId(titleId)
                    .author(author)
                    .role(role)
                    .build());
        }
    }

    private void linkPublisher(String titleId, String rawName) {
        String name = normalize(rawName);
        if (name == null) {
            return;
        }

        Publisher publisher = resolvePublisher(name);

        if (!titlePublisherRepository.existsByTitleIdAndPublisherId(titleId, publisher.getId())) {
            titlePublisherRepository.save(TitlePublisher.builder()
                    .titleId(titleId)
                    .publisher(publisher)
                    .build());
        }
    }

    private Author resolveAuthor(String name) {
        return authorCache.computeIfAbsent(name.toLowerCase(), key -> {
            String slug = Slugs.unique(name, authorRepository::existsBySlug);
            return authorRepository.save(Author.builder()
                    .name(name)
                    .slug(slug)
                    .build());
        });
    }

    private Publisher resolvePublisher(String name) {
        return publisherCache.computeIfAbsent(name.toLowerCase(), key -> {
            String slug = Slugs.unique(name, publisherRepository::existsBySlug);
            return publisherRepository.save(Publisher.builder()
                    .name(name)
                    .slug(slug)
                    .build());
        });
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.trim().replaceAll("\\s+", " ");
        return cleaned.isEmpty() ? null : cleaned;
    }
}
