package com.toonlira.infrastructure.persistence.mongo.adapter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.convert.QueryMapper;
import org.springframework.data.mongodb.core.query.BasicQuery;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import com.toonlira.application.manga.port.TitleRepositoryPort;
import com.toonlira.application.manga.port.TitleReferenceMatch;
import com.toonlira.application.manga.port.TitleSearchHit;
import com.toonlira.application.manga.service.TitleSearchText;
import com.toonlira.domain.category.valueobject.SortCriteria;
import com.toonlira.domain.manga.entity.Title;
import com.toonlira.domain.manga.valueobject.TitleAlias;
import com.toonlira.domain.manga.valueobject.TitleSearchMatchType;
import com.toonlira.infrastructure.persistence.mongo.repository.TitleMongoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Adapter que conecta o port {@link TitleRepositoryPort} ao Spring Data MongoDB.
 */
@Component
@RequiredArgsConstructor
public class TitleRepositoryAdapter implements TitleRepositoryPort {
    private final TitleMongoRepository mongoRepository;
    private final MongoTemplate mongoTemplate;

    @Override
    public List<Title> findAll() {
        return mongoRepository.findAll();
    }

    @Override
    public Optional<Title> findById(String id) {
        return mongoRepository.findById(id);
    }

    @Override
    public List<Title> findByIds(java.util.Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mongoRepository.findAllById(ids);
    }

    @Override
    public List<String> findVisibleIds(
            java.util.Collection<String> ids, boolean excludeAdult) {
        if (ids == null || ids.isEmpty()) return List.of();

        var query = new Query(Criteria.where("_id").in(ids));
        if (excludeAdult) query.addCriteria(Criteria.where("adult").ne(true));
        query.fields().include("_id");
        return mongoTemplate.find(query, Title.class).stream()
                .map(Title::getId)
                .toList();
    }

    @Override
    public Page<Title> findVisibleByIds(
            java.util.Collection<String> ids, boolean excludeAdult, Pageable pageable) {
        if (ids == null || ids.isEmpty()) return new PageImpl<>(List.of(), pageable, 0);

        var query = new Query(Criteria.where("_id").in(ids));
        if (excludeAdult) query.addCriteria(Criteria.where("adult").ne(true));
        return findPage(query, pageable);
    }

    @Override
    public List<Title> searchByName(String query) {
        if (query == null || query.isBlank()) return List.of();
        return mongoTemplate.find(buildNameSearchQuery(query), Title.class);
    }

    private static Query buildNameSearchQuery(String query) {
        var regex = java.util.regex.Pattern.quote(query);
        var crit = new Criteria().orOperator(
                Criteria.where("name.pt-BR").regex(regex, "i"),
                Criteria.where("name.en-US").regex(regex, "i"),
                Criteria.where("name.es-ES").regex(regex, "i")
        );
        return new Query(crit);
    }

    @Override
    public List<Title> findByGenresContainingAll(List<String> genres) {
        return mongoRepository.findByGenresContainingAll(genres);
    }

    @Override
    public Page<Title> findByFilters(TitleFilters filters, SortCriteria sort, long randomSeed,
                                     List<Locale> contentLocales, Pageable pageable) {
        Query query = buildFilterQuery(filters);
        long total = mongoTemplate.count(query, Title.class);
        if (pageable.getOffset() >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }

        List<Title> titles;
        if (sort == SortCriteria.ALPHABETICAL) {
            titles = findAlphabeticalPage(query, contentLocales, pageable);
        } else if (sort == null || sort == SortCriteria.MOST_RECENT) {
            Sort order = Sort.by(Sort.Direction.ASC, "_id");
            if (sort == SortCriteria.MOST_RECENT) {
                order = Sort.by(Sort.Direction.DESC, "createdAt").and(order);
            }
            titles = mongoTemplate.find(query.with(order)
                    .skip(pageable.getOffset()).limit(pageable.getPageSize()), Title.class);
        } else {
            titles = findComputedPage(query, sort, randomSeed, pageable);
        }

        return new PageImpl<>(titles, pageable, total);
    }

    private static Query buildFilterQuery(TitleFilters filters) {
        Query query = new Query();
        if (filters.genres() != null && !filters.genres().isEmpty()) {
            query.addCriteria(Criteria.where("genres").all(filters.genres()));
        }
        if (filters.status() != null && !"ALL".equalsIgnoreCase(filters.status())) {
            query.addCriteria(Criteria.where("status").is(filters.status().toUpperCase(Locale.ROOT)));
        }
        if (filters.adult() != null) {
            query.addCriteria(Criteria.where("adult").is(filters.adult()));
        }
        if (filters.authorTitleIds() != null) {
            query.addCriteria(Criteria.where("_id").in(filters.authorTitleIds()));
        }
        return query;
    }

    private List<Title> findAlphabeticalPage(Query query, List<Locale> locales, Pageable pageable) {
        Query projection = Query.of(query);
        projection.fields().include("_id", "name");
        // O comparator Java preserva a ordenação Unicode e os fallbacks de conteúdo.
        record SortKey(String id, String name) {}
        List<String> ids;
        try (var candidates = mongoTemplate.stream(projection, Title.class)) {
            ids = candidates.map(title -> new SortKey(title.getId(),
                            title.getName() == null ? "" : title.getName().resolvePreferred(locales)))
                    .sorted(Comparator.comparing(SortKey::name, String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(SortKey::id))
                    .skip(pageable.getOffset())
                    .limit(pageable.getPageSize())
                    .map(SortKey::id)
                    .toList();
        }

        if (ids.isEmpty()) {
            return List.of();
        }

        // Reaplica os filtros na hidratação caso um documento mude entre as duas leituras.
        Query pageQuery = new BasicQuery(new Document("$and", List.of(
                query.getQueryObject(), new Document("_id", new Document("$in", ids)))));
        var byId = new HashMap<String, Title>();
        mongoTemplate.find(pageQuery, Title.class).forEach(title -> byId.put(title.getId(), title));
        return ids.stream().filter(byId::containsKey).map(byId::get).toList();
    }

    private List<Title> findComputedPage(Query query, SortCriteria sort, long randomSeed, Pageable pageable) {
        var converter = mongoTemplate.getConverter();
        var entity = converter.getMappingContext().getRequiredPersistentEntity(Title.class);
        var match = new QueryMapper(converter).getMappedObject(query.getQueryObject(), entity);
        List<Document> pipeline = new ArrayList<>();
        pipeline.add(new Document("$match", match));

        Object sortKey = switch (sort) {
            case MOST_RATED -> {
                pipeline.add(new Document("$lookup", new Document("from", "reviews_aggregate")
                        .append("localField", "_id").append("foreignField", "_id").append("as", "_reviews")));
                yield new Document("$ifNull", List.of(new Document("$first", "$_reviews.ratingAverage"), 0));
            }
            case MOST_READ, ASCENSION -> popularitySortKey();
            case RANDOM -> new Document("$toHashedIndexKey",
                    new Document("id", "$_id").append("seed", new Document("$literal", randomSeed)));
            default -> throw new IllegalArgumentException("Unsupported computed sort: " + sort);
        };

        pipeline.add(new Document("$set", new Document("_filterSortKey", sortKey)));
        pipeline.add(new Document("$unset", "_reviews"));
        pipeline.add(new Document("$sort", new Document("_filterSortKey", sort == SortCriteria.ASCENSION ? 1 : -1)
                .append("_id", 1)));
        pipeline.add(new Document("$skip", pageable.getOffset()));
        pipeline.add(new Document("$limit", pageable.getPageSize()));

        return mongoTemplate.execute(Title.class, collection -> collection.aggregate(pipeline)
                .allowDiskUse(true)
                .map(document -> converter.read(Title.class, document))
                .into(new ArrayList<>()));
    }

    private static Document popularitySortKey() {
        // Valores legados incluem separadores e sufixos. Mantém a regra anterior de conservar dígitos e pontos.
        var input = new Document("$ifNull", List.of(new Document("$toString", "$popularity"), ""));
        var runs = new Document("$regexFindAll", new Document("input", input).append("regex", "[0-9.]+"));
        var number = new Document("$reduce", new Document("input", runs).append("initialValue", "")
                .append("in", new Document("$concat", List.of("$$value", "$$this.match"))));
        return new Document("$convert", new Document("input", number).append("to", "double")
                .append("onError", 0).append("onNull", 0));
    }

    @Override
    public Title save(Title title) {
        return mongoRepository.save(title);
    }

    @Override
    public void deleteById(String id) {
        mongoRepository.deleteById(id);
    }

    @Override
    public Page<Title> findAll(Pageable pageable) {
        return mongoRepository.findAll(pageable);
    }

    @Override
    public Page<Title> findAllExcludingAdult(Pageable pageable) {
        return findPage(new Query(Criteria.where("adult").ne(true)), pageable);
    }

    @Override
    public Page<Title> findByGenresContaining(String genre, Pageable pageable) {
        return mongoRepository.findByGenresContaining(genre, pageable);
    }

    @Override
    public Page<Title> findByGenreExcludingAdult(String genre, Pageable pageable) {
        return findPage(new Query(new Criteria().andOperator(
                Criteria.where("genres").is(genre), Criteria.where("adult").ne(true))), pageable);
    }

    @Override
    public Page<Title> searchByName(String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return new org.springframework.data.domain.PageImpl<>(List.of(), pageable, 0);
        }
        Query q = buildNameSearchQuery(query);
        long total = mongoTemplate.count(q, Title.class);
        var results = mongoTemplate.find(q.with(pageable), Title.class);
        return new org.springframework.data.domain.PageImpl<>(results, pageable, total);
    }

    @Override
    public Page<Title> searchByNameExcludingAdult(String query, Pageable pageable) {
        if (query == null || query.isBlank()) return findAllExcludingAdult(pageable);
        Query q = buildNameSearchQuery(query);
        q.addCriteria(Criteria.where("adult").ne(true));
        return findPage(q, pageable);
    }

    @Override
    public Page<TitleSearchHit> searchGlobal(
            String normalizedQuery,
            List<String> contentLanguageTags,
            Map<String, TitleReferenceMatch> relationalMatches,
            boolean excludeAdult,
            Pageable pageable) {
        var grams = TitleSearchText.grams(normalizedQuery);
        if (grams.isEmpty() && relationalMatches.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        var relationalIds = List.copyOf(relationalMatches.keySet());
        var alternatives = new ArrayList<Document>();
        if (!grams.isEmpty()) {
            alternatives.add(new Document("searchIndex.grams", new Document("$all", grams)));
        }
        if (!relationalIds.isEmpty()) {
            alternatives.add(new Document("$expr", new Document("$in", List.of(
                    new Document("$toString", "$_id"),
                    relationalIds))));
        }

        Document match = alternatives.size() == 1
                ? alternatives.getFirst()
                : new Document("$or", alternatives);
        if (excludeAdult) {
            match = new Document("$and", List.of(
                    match,
                    new Document("adult", new Document("$ne", true))));
        }

        var primaryTag = contentLanguageTags == null || contentLanguageTags.isEmpty()
                ? "pt-BR"
                : contentLanguageTags.getFirst();
        var primaryName = new Document("$ifNull", List.of(
                "$searchIndex.normalizedNames." + primaryTag,
                new Document("$ifNull", List.of("$searchIndex.normalizedNames.pt-BR", ""))));
        var allNames = new Document("$objectToArray",
                new Document("$ifNull", List.of("$searchIndex.normalizedNames", new Document())));
        var allAliases = new Document("$ifNull", List.of("$searchIndex.normalizedAliases", List.of()));

        var rank = new Document("$switch", new Document("branches", List.of(
                branch(new Document("$eq", List.of(primaryName, normalizedQuery)), 0),
                branch(regexMatch(primaryName, "^" + normalizedQuery), 1),
                branch(regexMatch(primaryName, normalizedQuery), 2),
                branch(anyNameMatches(allNames, primaryName, normalizedQuery), 3),
                branch(anyValueMatches(allAliases, normalizedQuery), 3),
                branch(idsCondition(relationalMatches, TitleSearchMatchType.AUTHOR), 4),
                branch(idsCondition(relationalMatches, TitleSearchMatchType.ARTIST), 4),
                branch(idsCondition(relationalMatches, TitleSearchMatchType.PUBLISHER), 4),
                branch(idsCondition(relationalMatches, TitleSearchMatchType.GROUP), 4)
        )).append("default", 99));

        var pipeline = List.of(
                new Document("$match", match),
                new Document("$addFields", new Document("_searchRank", rank)
                        .append("_searchPopularity", new Document("$convert", new Document("input", "$popularity")
                                .append("to", "double")
                                .append("onError", 0)
                                .append("onNull", 0)))),
                new Document("$match", new Document("_searchRank", new Document("$lt", 99))),
                new Document("$sort", new Document("_searchRank", 1)
                        .append("_searchPopularity", -1)
                        .append("name.pt-BR", 1)),
                new Document("$facet", new Document("content", List.of(
                        new Document("$skip", pageable.getOffset()),
                        new Document("$limit", pageable.getPageSize())))
                        .append("total", List.of(new Document("$count", "value"))))
        );

        var facet = mongoTemplate.getCollection("titles").aggregate(pipeline).first();
        if (facet == null) return new PageImpl<>(List.of(), pageable, 0);

        @SuppressWarnings("unchecked")
        var documents = (List<Document>) facet.getOrDefault("content", List.of());
        @SuppressWarnings("unchecked")
        var totalDocuments = (List<Document>) facet.getOrDefault("total", List.of());
        long total = totalDocuments.isEmpty()
                ? 0
                : ((Number) totalDocuments.getFirst().get("value")).longValue();

        var hits = documents.stream()
                .map(document -> toSearchHit(document, contentLanguageTags, normalizedQuery, relationalMatches))
                .toList();
        return new PageImpl<>(hits, pageable, total);
    }

    private TitleSearchHit toSearchHit(
            Document document,
            List<String> contentLanguageTags,
            String normalizedQuery,
            Map<String, TitleReferenceMatch> relationalMatches) {
        var rank = ((Number) document.getOrDefault("_searchRank", 99)).intValue();
        var title = mongoTemplate.getConverter().read(Title.class, document);

        if (rank <= 2) {
            return new TitleSearchHit(title, TitleSearchMatchType.TITLE,
                    resolvePrimaryName(title, contentLanguageTags));
        }
        if (rank == 3) {
            return new TitleSearchHit(title, TitleSearchMatchType.ALTERNATE_TITLE,
                    resolveAlternateNameOrAlias(title, contentLanguageTags, normalizedQuery));
        }

        var relational = relationalMatches.get(title.getId());
        return relational == null
                ? new TitleSearchHit(title, TitleSearchMatchType.TITLE, resolvePrimaryName(title, contentLanguageTags))
                : new TitleSearchHit(title, relational.type(), relational.matchedText());
    }

    private static String resolvePrimaryName(Title title, List<String> tags) {
        if (title.getName() == null) return "";
        if (tags != null) {
            for (var tag : tags) {
                var value = title.getName().values().get(tag);
                if (value != null && !value.isBlank()) return value;
            }
        }
        return title.getName().resolve(java.util.Locale.forLanguageTag("pt-BR"));
    }

    private static String resolveAlternateNameOrAlias(Title title, List<String> tags, String query) {
        var primary = resolvePrimaryName(title, tags);
        if (title.getName() != null) {
            var translated = title.getName().values().values().stream()
                    .filter(value -> value != null && !value.equals(primary))
                    .filter(value -> TitleSearchText.normalize(value).contains(query))
                    .findFirst();
            if (translated.isPresent()) return translated.get();
        }

        return title.getAliases().stream()
                .filter(alias -> alias != null && alias.getName() != null)
                .map(TitleAlias::getName)
                .filter(value -> TitleSearchText.normalize(value).contains(query))
                .findFirst()
                .orElse(primary);
    }

    private static Document branch(Object condition, int rank) {
        return new Document("case", condition).append("then", rank);
    }

    private static Document regexMatch(Object input, String regex) {
        return new Document("$regexMatch", new Document("input",
                new Document("$ifNull", List.of(input, ""))).append("regex", regex));
    }

    private static Document anyNameMatches(Object allNames, Object primaryName, String query) {
        var mapped = new Document("$map", new Document("input", allNames)
                .append("as", "entry")
                .append("in", new Document("$and", List.of(
                        new Document("$ne", List.of("$$entry.v", primaryName)),
                        regexMatch("$$entry.v", query)))));
        return new Document("$anyElementTrue", mapped);
    }

    private static Document anyValueMatches(Object values, String query) {
        var mapped = new Document("$map", new Document("input", values)
                .append("as", "value")
                .append("in", regexMatch("$$value", query)));
        return new Document("$anyElementTrue", mapped);
    }

    private static Document idsCondition(
            Map<String, TitleReferenceMatch> matches,
            TitleSearchMatchType type) {
        var ids = matches.values().stream()
                .filter(match -> match.type() == type)
                .map(TitleReferenceMatch::titleId)
                .distinct()
                .toList();
        return new Document("$in", List.of(new Document("$toString", "$_id"), ids));
    }

    private Page<Title> findPage(Query query, Pageable pageable) {
        long total = mongoTemplate.count(query, Title.class);
        var results = mongoTemplate.find(query.with(pageable), Title.class);
        return new org.springframework.data.domain.PageImpl<>(results, pageable, total);
    }

    @Override
    public Page<Title> findByGenresContainingAll(List<String> genres, Pageable pageable) {
        return mongoRepository.findByGenresContainingAll(genres, pageable);
    }

    @Override
    public long count() {
        return mongoRepository.count();
    }

    @Override
    public long countByStatus(String status) {
        Query query = new Query(Criteria.where("status").is(status));

        return mongoTemplate.count(query, Title.class);
    }

}
