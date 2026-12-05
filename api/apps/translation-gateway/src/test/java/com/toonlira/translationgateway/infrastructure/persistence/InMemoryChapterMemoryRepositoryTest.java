package com.toonlira.translationgateway.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.translationgateway.domain.translation.LanguagePair;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryChapterMemoryRepositoryTest {
    private static final Instant NOW = Instant.parse("2026-11-18T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final LanguagePair PAIR = new LanguagePair("en", "pt-BR");
    private final InMemoryChapterMemoryRepository memory = new InMemoryChapterMemoryRepository(CLOCK);

    @Test
    void theFirstDecisionOfAChapterWinsAndStaysInsideItsInstallationContextAndPair() {
        var owner = UUID.randomUUID();
        var other = UUID.randomUUID();
        var chapter = UUID.randomUUID();
        memory.remember(owner, chapter, PAIR, Map.of("Basil", "Manjericão"), List.of("Basil"), NOW, NOW.plusSeconds(3600));
        // A page deciding the same term later does not change it.
        memory.remember(owner, chapter, PAIR, Map.of("Basil", "Basil"), List.of("Basil"), NOW.plusSeconds(5), NOW.plusSeconds(3605));
        assertThat(memory.find(owner, chapter, PAIR, NOW.plusSeconds(10))).isEqualTo(Map.of("Basil", "Manjericão"));
        // Another chapter, another installation or another pair sees nothing.
        assertThat(memory.find(owner, UUID.randomUUID(), PAIR, NOW)).isEmpty();
        assertThat(memory.find(other, chapter, PAIR, NOW)).isEmpty();
        assertThat(memory.find(owner, chapter, new LanguagePair("en", "es"), NOW)).isEmpty();
        // A page of the chapter writing the word in lower case forgets it, only in that chapter.
        memory.remember(other, chapter, PAIR, Map.of("Basil", "Basil"), List.of(), NOW, NOW.plusSeconds(3600));
        memory.forget(owner, chapter, PAIR, List.of("Basil", "Thyme"));
        assertThat(memory.find(owner, chapter, PAIR, NOW.plusSeconds(10))).isEmpty();
        assertThat(memory.find(other, chapter, PAIR, NOW.plusSeconds(10))).isEqualTo(Map.of("Basil", "Basil"));
    }

    @Test
    void termsExpireWithTheResultRetentionUnlessALaterPageUsesThemAgain() {
        var owner = UUID.randomUUID();
        var chapter = UUID.randomUUID();
        memory.remember(owner, chapter, PAIR, Map.of("Basil", "Manjericão", "Sage", "Sálvia"), List.of(), NOW, NOW.plusSeconds(3600));
        // A later page uses "Basil" again: renewed; "Sage" is not.
        memory.remember(owner, chapter, PAIR, Map.of(), List.of("Basil"), NOW.plusSeconds(1800), NOW.plusSeconds(5400));
        assertThat(memory.find(owner, chapter, PAIR, NOW.plusSeconds(4000))).isEqualTo(Map.of("Basil", "Manjericão"));
        assertThat(memory.find(owner, chapter, PAIR, NOW.plusSeconds(5400))).isEmpty();
        // An expired term is decided anew by the next page that needs it.
        memory.remember(owner, chapter, PAIR, Map.of("Sage", "Salva"), List.of("Sage"), NOW.plusSeconds(6000), NOW.plusSeconds(9600));
        assertThat(memory.find(owner, chapter, PAIR, NOW.plusSeconds(6001))).isEqualTo(Map.of("Sage", "Salva"));
        // The cleanup deletes only what expired.
        assertThat(memory.deleteExpired(NOW.plusSeconds(6001), 1)).isEqualTo(1);
        assertThat(memory.deleteExpired(NOW.plusSeconds(6001), 1)).isZero();
        assertThat(memory.find(owner, chapter, PAIR, NOW.plusSeconds(6001))).containsEntry("Sage", "Salva");
    }

    @Test
    void boundsBothTheNumberOfScopesAndTheTermsInEachScope() {
        var owner = UUID.randomUUID();
        var chapter = UUID.randomUUID();
        var terms = new LinkedHashMap<String, String>();
        for (int index = 0; index <= InMemoryChapterMemoryRepository.MAX_TERMS; index++) {
            terms.put("name" + index, "Nome" + index);
        }
        memory.remember(owner, chapter, PAIR, terms, List.of(), NOW, NOW.plusSeconds(3600));
        assertThat(memory.find(owner, chapter, PAIR, NOW))
            .hasSize(InMemoryChapterMemoryRepository.MAX_TERMS).doesNotContainKey("name0");

        for (int index = 0; index < InMemoryChapterMemoryRepository.MAX_SCOPES; index++) {
            memory.remember(owner, UUID.randomUUID(), PAIR, Map.of("name", "Nome"), List.of(), NOW, NOW.plusSeconds(3600));
        }
        assertThat(memory.find(owner, chapter, PAIR, NOW)).isEmpty();
    }

    @Test
    void aNewInstanceHasNoTermsAndRenewalCannotExceedOneDay() {
        var owner = UUID.randomUUID();
        var chapter = UUID.randomUUID();
        var day = NOW.plusSeconds(86400);
        memory.remember(owner, chapter, PAIR, Map.of("Sage", "Sálvia"), List.of(), NOW, day);
        memory.remember(owner, chapter, PAIR, Map.of(), List.of("Sage"), day.minusSeconds(1), day.plusSeconds(3600));
        assertThat(memory.find(owner, chapter, PAIR, day.minusSeconds(1))).containsEntry("Sage", "Sálvia");
        assertThat(new InMemoryChapterMemoryRepository(CLOCK).find(owner, chapter, PAIR, NOW)).isEmpty();
        assertThat(memory.find(owner, chapter, PAIR, day)).isEmpty();
    }
}
