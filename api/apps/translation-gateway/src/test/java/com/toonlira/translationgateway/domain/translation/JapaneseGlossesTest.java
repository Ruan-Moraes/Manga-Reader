package com.toonlira.translationgateway.domain.translation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JapaneseGlossesTest {
    private static final String OPTIONS = " Com pressa; muito apressado; querendo ir embora.";

    @Test
    void selectsTheLeadingGlossOnlyForRepeatedKanaInFreeText() {
        assertThat(select("そわそわ", "text_free", OPTIONS)).isEqualTo("Com pressa");
        assertThat(select("ワクワク", "text_free", OPTIONS)).isEqualTo("Com pressa");
        assertThat(select("そわそわ", "text_bubble", OPTIONS)).isEqualTo(OPTIONS);
        assertThat(select("それから", "text_free", OPTIONS)).isEqualTo(OPTIONS);
        assertThat(select("そわそわ", "text_free", "Pare; espere!")).isEqualTo("Pare; espere!");
        assertThat(select("そわそわ", "text_free", "Sim; Ana chegou; até logo.")).isEqualTo("Sim; Ana chegou; até logo.");
    }

    private String select(String text, String kind, String options) {
        var id = UUID.randomUUID();
        var request = new TranslationRequest(UUID.randomUUID(), new LanguagePair("ja", "pt-BR"),
            List.of(new TranslationRequest.Region(id, 0, text, kind)));
        var response = new TranslationResponse(List.of(new TranslationResponse.Region(id, options)));
        return JapaneseGlosses.select(request, response).regions().getFirst().translatedText();
    }
}
