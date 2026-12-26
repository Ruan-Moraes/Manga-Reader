package com.toonlira.translationgateway.infrastructure.translation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.google.cloud.vision.v1.ImageAnnotatorClient;
import com.google.genai.Client;
import com.toonlira.translationgateway.application.port.GcpBudget;
import com.toonlira.translationgateway.domain.GatewayErrorCode;
import com.toonlira.translationgateway.domain.GatewayException;
import com.toonlira.translationgateway.infrastructure.GcpRates;
import com.toonlira.translationgateway.infrastructure.ocr.VisionOcrAdapter;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GcpBudgetGuardTest {
    @Test
    void refusesPageMosaicAndRefinementBeforeTransmission() {
        var amounts = new ArrayList<Integer>();
        GcpBudget denied = cents -> {
            amounts.add(cents);
            throw new GatewayException(GatewayErrorCode.QUOTA_EXCEEDED, 429, false);
        };
        var vision = mock(ImageAnnotatorClient.class);
        var vertex = mock(Client.class);
        var ocr = new VisionOcrAdapter(vision, "test-project", denied);
        var gemini = new VertexGeminiClient(vertex, "gemini-3.8-flash", denied);
        assertThatThrownBy(() -> ocr.recognize(new byte[]{1}, "en", UUID.randomUUID(), 50, 50))
            .isInstanceOf(GatewayException.class);
        assertThatThrownBy(() -> ocr.recognizeImage(new byte[]{1}, "ja", 50, 50))
            .isInstanceOf(GatewayException.class);
        assertThatThrownBy(() -> gemini.generate("system", "user")).isInstanceOf(GatewayException.class);
        assertThat(amounts).containsExactly(2, 2, 109);
        verifyNoInteractions(vision, vertex);
    }

    @Test
    void roundsUpPerCallCountsUnicodeCodePointsAndRejectsUnpricedModels() {
        assertThat(GcpRates.translation("😀".repeat(500), "a".repeat(500))).isEqualTo(7);
        assertThat(GcpRates.translation("a", "b".repeat(1000))).isEqualTo(8);
        assertThat(GcpRates.translationReservation("a".repeat(30_000))).isEqualTo(1_050);
        assertThatThrownBy(() -> GcpRates.gemini("unknown", "", "", 1024))
            .isInstanceOf(IllegalStateException.class);
    }
}
