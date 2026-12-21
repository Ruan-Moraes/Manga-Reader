package com.toonlira.translationgateway.application.port;

import com.toonlira.translationgateway.domain.translation.LanguagePair;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Terms a chapter (an installation's opaque context reference) already translated, per language pair. Terms are page
 * content: the gateway keeps them in bounded process memory.
 */
public interface ChapterMemoryRepository {
    /** Unexpired decided terms (source term -> translation) of the chapter. */
    Map<String, String> find(UUID installationId, UUID contextRef, LanguagePair pair, Instant now);

    /**
     * Stores terms not decided yet (a term another page decided first keeps its translation) and renews the expiry of
     * {@code used} terms already there to {@code expiresAt}.
     */
    void remember(UUID installationId, UUID contextRef, LanguagePair pair, Map<String, String> decided,
                  Iterable<String> used, Instant now, Instant expiresAt);

    /** Forgets decided terms the chapter turned out to write as ordinary words (see ChapterTerms#ordinaryWords). */
    void forget(UUID installationId, UUID contextRef, LanguagePair pair, java.util.Collection<String> terms);
}
