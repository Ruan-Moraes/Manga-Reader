package com.toonlira.translationgateway.domain.translation;

import java.util.HashSet;
import java.util.UUID;
import java.util.regex.Pattern;

/** Some machine translations of a single mimetic word are a list of dictionary senses. */
public final class JapaneseGlosses {
    private static final Pattern REPEATED = Pattern.compile("([\\p{IsHiragana}\\p{IsKatakana}]{2,3})\\1");
    // Only a list of short, unpunctuated glosses. Names, numbers, sentence boundaries and dialogue stay verbatim.
    private static final Pattern LIST = Pattern.compile("([\\p{L}]+(?: +\\p{Ll}+){1,4})(?:; +\\p{Ll}+(?: +\\p{Ll}+){1,7}){2,4}\\.?");
    private JapaneseGlosses() { }

    public static TranslationResponse select(TranslationRequest request, TranslationResponse machine) {
        if (!"ja".equals(request.pair().source()) || !"pt-BR".equals(request.pair().target())) return machine;
        var eligible = new HashSet<UUID>();
        for (var region : request.regions()) {
            if ("text_free".equals(region.kind()) && REPEATED.matcher(region.sourceText().strip()).matches())
                eligible.add(region.id());
        }
        if (eligible.isEmpty()) return machine;
        return new TranslationResponse(machine.regions().stream().map(region -> {
            if (!eligible.contains(region.id())) return region;
            var senses = LIST.matcher(region.translatedText().strip());
            return senses.matches() ? new TranslationResponse.Region(region.id(), senses.group(1)) : region;
        }).toList());
    }
}
