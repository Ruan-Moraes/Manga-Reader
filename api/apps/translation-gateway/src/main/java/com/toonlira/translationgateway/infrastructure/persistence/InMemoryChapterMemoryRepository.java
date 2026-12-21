package com.toonlira.translationgateway.infrastructure.persistence;

import com.toonlira.translationgateway.application.port.ChapterMemoryRepository;
import com.toonlira.translationgateway.domain.translation.ChapterTerm;
import com.toonlira.translationgateway.domain.translation.ChapterTerms;
import com.toonlira.translationgateway.domain.translation.LanguagePair;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Bounded, process-local chapter glossary. A client can reseed after eviction or restart. */
@Component
public final class InMemoryChapterMemoryRepository implements ChapterMemoryRepository {
    static final int MAX_SCOPES = 32;
    static final int MAX_TERMS = 256;
    private static final Duration MAX_LIFETIME = Duration.ofDays(1);

    private final Clock clock;
    private final LinkedHashMap<Scope, LinkedHashMap<String, Term>> chapters = new LinkedHashMap<>(16, 0.75f, true);

    public InMemoryChapterMemoryRepository(Clock clock) { this.clock = clock; }

    @Override
    public synchronized Map<String, String> find(UUID installationId, UUID contextRef, LanguagePair pair, Instant now) {
        var terms = chapters.get(new Scope(installationId, contextRef, pair));
        if (terms == null) return Map.of();
        var current = new LinkedHashMap<String, String>();
        terms.forEach((source, term) -> {
            if (term.expiresAt().isAfter(now)) current.put(source, term.translation());
        });
        return Map.copyOf(current);
    }

    @Override
    public synchronized void remember(UUID installationId, UUID contextRef, LanguagePair pair, Map<String, String> decided,
                                      Iterable<String> used, Instant now, Instant expiresAt) {
        if (!expiresAt.isAfter(now)) return;
        var scope = new Scope(installationId, contextRef, pair);
        var terms = chapters.get(scope);
        if (terms == null) {
            if (decided.isEmpty()) return;
            terms = new LinkedHashMap<>();
            chapters.put(scope, terms);
        }
        var expiry = earlier(expiresAt, now.plus(MAX_LIFETIME));
        for (var entry : decided.entrySet()) {
            var source = entry.getKey();
            var translation = entry.getValue();
            if (!ChapterTerm.usable(source, ChapterTerms.MAX_TERM_LENGTH)
                || !ChapterTerm.usable(translation, 2 * ChapterTerms.MAX_TERM_LENGTH)) continue;
            var existing = terms.get(source);
            if (existing != null && existing.expiresAt().isAfter(now)) continue;
            terms.remove(source);
            terms.put(source, new Term(translation, now, expiry));
            if (terms.size() > MAX_TERMS) terms.pollFirstEntry();
        }
        for (var source : used) {
            var term = terms.get(source);
            if (term != null && term.expiresAt().isAfter(now) && expiresAt.isAfter(term.expiresAt())) {
                terms.put(source, new Term(term.translation(), term.createdAt(),
                    earlier(expiresAt, term.createdAt().plus(MAX_LIFETIME))));
            }
        }
        if (terms.isEmpty()) chapters.remove(scope);
        if (chapters.size() > MAX_SCOPES) chapters.pollFirstEntry();
    }

    @Override
    public synchronized void forget(UUID installationId, UUID contextRef, LanguagePair pair, Collection<String> terms) {
        var scope = new Scope(installationId, contextRef, pair);
        var current = chapters.get(scope);
        if (current == null) return;
        terms.forEach(current::remove);
        if (current.isEmpty()) chapters.remove(scope);
    }

    synchronized int deleteExpired(Instant now, int limit) {
        int deleted = 0;
        var scopes = chapters.values().iterator();
        while (scopes.hasNext() && deleted < limit) {
            var current = scopes.next();
            var terms = current.values().iterator();
            while (terms.hasNext() && deleted < limit) {
                if (terms.next().expiresAt().isAfter(now)) continue;
                terms.remove();
                deleted++;
            }
            if (current.isEmpty()) scopes.remove();
        }
        return deleted;
    }

    @Scheduled(fixedDelay = 60_000)
    public void cleanExpired() {
        deleteExpired(clock.instant(), MAX_SCOPES * MAX_TERMS);
    }

    private static Instant earlier(Instant first, Instant second) {
        return first.isBefore(second) ? first : second;
    }

    private record Scope(UUID installationId, UUID contextRef, LanguagePair pair) { }
    private record Term(String translation, Instant createdAt, Instant expiresAt) {
        @Override public String toString() { return "Term[redacted]"; }
    }
}
