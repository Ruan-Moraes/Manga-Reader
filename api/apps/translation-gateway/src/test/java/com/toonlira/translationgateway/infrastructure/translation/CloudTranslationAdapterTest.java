package com.toonlira.translationgateway.infrastructure.translation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.cloud.translate.v3.TranslateTextRequest;
import com.google.cloud.translate.v3.TranslateTextResponse;
import com.google.cloud.translate.v3.TranslationServiceClient;
import com.toonlira.translationgateway.domain.GatewayErrorCode;
import com.toonlira.translationgateway.domain.GatewayException;
import com.toonlira.translationgateway.domain.translation.LanguagePair;
import com.toonlira.translationgateway.domain.translation.TranslationRequest;
import com.toonlira.translationgateway.domain.translation.TranslationResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CloudTranslationAdapterTest {
    private static final UUID FIRST = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
    private static final UUID SECOND = UUID.fromString("550e8400-e29b-41d4-a716-446655440002");
    private static final String MODEL = "projects/test-project/locations/global/models/general/translation-llm";

    @Test
    void refusesBeforeTransmissionAndKeepsTheReservationOnTimeout() {
        var client = mock(TranslationServiceClient.class);
        var page = request("en", "pt-BR");
        var denied = new CloudTranslationAdapter(client, "test-project", cents -> {
            throw new GatewayException(GatewayErrorCode.QUOTA_EXCEEDED, 429, false);
        });
        assertCode(() -> denied.translate(page), GatewayErrorCode.QUOTA_EXCEEDED);
        org.mockito.Mockito.verifyNoInteractions(client);

        var events = new java.util.ArrayList<String>();
        var allowed = new CloudTranslationAdapter(client, "test-project", cents -> {
            assertThat(cents).isGreaterThanOrEqualTo(210);
            events.add("reserve");
            return actual -> events.add("settle");
        });
        when(client.translateText(any(TranslateTextRequest.class))).thenAnswer(call -> {
            events.add("rpc");
            throw new IllegalStateException();
        });
        assertCode(() -> allowed.translate(page), GatewayErrorCode.TRANSLATION_UNAVAILABLE);
        assertThat(events).containsExactly("reserve", "rpc");
    }

    @Test
    void sendsOneContextualGlobalRequestWithOpaqueIdsAndPreservesChineseVariants() {
        var client = mock(TranslationServiceClient.class);
        var request = request("zh-Hant", "zh-Hans");
        when(client.translateText(any(TranslateTextRequest.class))).thenReturn(response(
            "<div><p data-region=\"" + SECOND + "\">第二</p><p data-region=\"" + FIRST + "\">第一 &amp; &lt;安全&gt;</p></div>"));

        var result = new CloudTranslationAdapter(client, "test-project", cents -> actual -> {}).translate(request);

        var capture = ArgumentCaptor.forClass(TranslateTextRequest.class);
        verify(client, times(1)).translateText(capture.capture());
        var rpc = capture.getValue();
        assertThat(rpc.getParent()).isEqualTo("projects/test-project/locations/global");
        assertThat(rpc.getModel()).isEqualTo(MODEL);
        assertThat(rpc.getSourceLanguageCode()).isEqualTo("zh-Hant");
        assertThat(rpc.getTargetLanguageCode()).isEqualTo("zh-Hans");
        assertThat(rpc.getMimeType()).isEqualTo("text/html");
        assertThat(rpc.getContentsCount()).isOne();
        assertThat(rpc.getContents(0)).contains("data-region=\"" + FIRST + "\"", "data-region=\"" + SECOND + "\"")
            .contains("&lt;unsafe&gt;").doesNotContain("<unsafe>");
        assertThat(result.regions()).extracting(region -> region.id()).containsExactly(SECOND, FIRST);
        assertThat(result.regions().get(1).translatedText()).isEqualTo("第一 & <安全>");
    }

    @Test
    void pinsCanonicalProjectNumberAndRejectsAnotherProjectOrModel() {
        var client = mock(TranslationServiceClient.class);
        var adapter = new CloudTranslationAdapter(client, "123456789012", cents -> actual -> {});
        var request = request("en", "pt-BR");
        var text = "<div><p data-region=\"" + FIRST + "\">Primeiro</p><p data-region=\"" + SECOND + "\">Segundo</p></div>";
        var canonical = "projects/123456789012/locations/global/models/general/translation-llm";
        var response = TranslateTextResponse.newBuilder();
        response.addTranslationsBuilder().setModel(canonical).setTranslatedText(text);
        when(client.translateText(any(TranslateTextRequest.class))).thenReturn(response.build());
        assertThat(adapter.translate(request).regions()).hasSize(2);
        var capture = ArgumentCaptor.forClass(TranslateTextRequest.class);
        verify(client).translateText(capture.capture());
        assertThat(capture.getValue().getModel()).isEqualTo(canonical);
        for (var rejected : List.of(canonical.replace("123456789012", "987654321098"),
            canonical.replace("translation-llm", "nmt"), canonical.replace("global", "us-central1"))) {
            var invalid = TranslateTextResponse.newBuilder();
            invalid.addTranslationsBuilder().setModel(rejected).setTranslatedText(text);
            when(client.translateText(any(TranslateTextRequest.class))).thenReturn(invalid.build());
            assertCode(() -> adapter.translate(request), GatewayErrorCode.TRANSLATION_INVALID_RESPONSE);
        }
    }

    @Test
    void rejectsOversizedWholeRequestBeforeCallingProvider() {
        var client = mock(TranslationServiceClient.class);
        var regions = java.util.stream.IntStream.range(0, 15).mapToObj(index ->
            new TranslationRequest.Region(UUID.randomUUID(), index, "x".repeat(4096))).toList();
        var request = new TranslationRequest(UUID.randomUUID(), new LanguagePair("ja", "pt-BR"), regions);

        assertCode(() -> new CloudTranslationAdapter(client, "test-project", cents -> actual -> {}).translate(request),
            GatewayErrorCode.TRANSLATION_INVALID_REQUEST);
        verify(client, times(0)).translateText(any(TranslateTextRequest.class));
    }

    @Test
    void mapsTransportFailureWithoutRetryOrRawMessage() {
        var client = mock(TranslationServiceClient.class);
        when(client.translateText(any(TranslateTextRequest.class)))
            .thenThrow(new IllegalStateException("sensitive provider response"));
        var adapter = new CloudTranslationAdapter(client, "test-project", cents -> actual -> {});

        assertThatThrownBy(() -> adapter.translate(request("ja", "pt-BR")))
            .isInstanceOfSatisfying(GatewayException.class, error -> {
                assertThat(error.code()).isEqualTo(GatewayErrorCode.TRANSLATION_UNAVAILABLE);
                assertThat(error.getMessage()).doesNotContain("sensitive");
                assertThat(error.getCause()).isNull();
            });
        verify(client, times(1)).translateText(any(TranslateTextRequest.class));
    }

    @Test
    void rejectsMissingDuplicateOrMalformedMarkersAndModelFallback() {
        var client = mock(TranslationServiceClient.class);
        var adapter = new CloudTranslationAdapter(client, "test-project", cents -> actual -> {});
        var request = request("ja", "pt-BR");
        for (var text : List.of(
            "<div><p data-region=\"" + FIRST + "\">Only one</p></div>",
            "<div><p data-region=\"" + FIRST + "\">A</p><p data-region=\"" + FIRST + "\">B</p></div>",
            "<div><script>bad</script></div>")) {
            when(client.translateText(any(TranslateTextRequest.class))).thenReturn(response(text));
            assertCode(() -> adapter.translate(request), GatewayErrorCode.TRANSLATION_INVALID_RESPONSE);
        }
        var fallback = TranslateTextResponse.newBuilder();
        fallback.addTranslationsBuilder().setModel("projects/test-project/locations/global/models/general/nmt")
            .setTranslatedText("<div></div>");
        when(client.translateText(any(TranslateTextRequest.class))).thenReturn(fallback.build());
        assertCode(() -> adapter.translate(request), GatewayErrorCode.TRANSLATION_INVALID_RESPONSE);
    }

    @Test
    void acceptsProviderEchoingTheProjectNumberInTheModel() {
        var client = mock(TranslationServiceClient.class);
        var request = request("en", "pt-BR");
        var numbered = TranslateTextResponse.newBuilder();
        numbered.addTranslationsBuilder()
            .setModel("projects/322587816101/locations/global/models/general/translation-llm")
            .setTranslatedText("<div><p data-region=\"" + FIRST + "\">um</p><p data-region=\"" + SECOND + "\">dois</p></div>");
        when(client.translateText(any(TranslateTextRequest.class))).thenReturn(numbered.build());

        assertThat(new CloudTranslationAdapter(client, "test-project", cents -> actual -> {}).translate(request).regions()).hasSize(2);
    }

    @Test
    void eachParagraphOfARegionIsTranslatedApartAndTheBlankLineComesBack() {
        var client = mock(TranslationServiceClient.class);
        var sent = new java.util.ArrayList<String>();
        // The provider stand-in prefixes every piece, like a translation; the HTML itself carries no line breaks.
        when(client.translateText(any(TranslateTextRequest.class))).thenAnswer(call -> {
            String content = call.<TranslateTextRequest>getArgument(0).getContents(0);
            sent.add(content);
            return response(content.replaceAll("(<p data-region=\"[^\"]+\">)", "$1pt "));
        });
        var request = new TranslationRequest(UUID.randomUUID(), new LanguagePair("en", "pt-BR"), List.of(
            new TranslationRequest.Region(FIRST, 0, "First paragraph ends.\n\nSecond paragraph."),
            new TranslationRequest.Region(SECOND, 1, "speech")));

        var result = new CloudTranslationAdapter(client, "test-project", cents -> actual -> {}).translate(request).regions();

        assertThat(result).extracting(TranslationResponse.Region::translatedText)
            .containsExactly("pt First paragraph ends.\n\npt Second paragraph.", "pt speech");
        assertThat(sent).singleElement().satisfies(html -> assertThat(html).doesNotContain("\n").contains(SECOND.toString()));
    }

    @Test
    void doesNotCallProviderForAnEmptyPage() {
        var client = mock(TranslationServiceClient.class);
        var request = new TranslationRequest(UUID.randomUUID(), new LanguagePair("en", "pt-BR"), List.of());
        assertThat(new CloudTranslationAdapter(client, "test-project", cents -> actual -> {}).translate(request).regions()).isEmpty();
        verify(client, times(0)).translateText(any(TranslateTextRequest.class));
    }

    @Test
    void settingsPinGlobalEndpointAndOneAttempt() {
        var settings = TranslationClientFactory.settings();
        assertThat(((com.google.api.gax.core.InstantiatingExecutorProvider) settings.getExecutorProvider()).getExecutorThreadCount()).isEqualTo(2);
        assertThat(settings.getEndpoint()).isEqualTo(CloudTranslationAdapter.ENDPOINT);
        assertThat(settings.translateTextSettings().getRetryableCodes()).isEmpty();
        assertThat(settings.translateTextSettings().getRetrySettings().getMaxAttempts()).isOne();
        assertThat(settings.translateTextSettings().getRetrySettings().getTotalTimeoutDuration())
            .isEqualTo(TranslationClientFactory.DEADLINE);
    }

    private static TranslationRequest request(String source, String target) {
        return new TranslationRequest(UUID.randomUUID(), new LanguagePair(source, target), List.of(
            new TranslationRequest.Region(FIRST, 0, "first <unsafe>"),
            new TranslationRequest.Region(SECOND, 1, "second")));
    }

    private static TranslateTextResponse response(String translatedText) {
        var response = TranslateTextResponse.newBuilder();
        response.addTranslationsBuilder().setModel(MODEL).setTranslatedText(translatedText);
        return response.build();
    }

    private static void assertCode(Runnable action, GatewayErrorCode expected) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(GatewayException.class,
            error -> assertThat(error.code()).isEqualTo(expected));
    }
}
