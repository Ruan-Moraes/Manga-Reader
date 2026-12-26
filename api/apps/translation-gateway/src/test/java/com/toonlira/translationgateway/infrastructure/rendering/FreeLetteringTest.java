package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.translationgateway.domain.ocr.Lexicon;
import com.toonlira.translationgateway.domain.rendering.CaptionFilter;
import com.toonlira.translationgateway.domain.translation.JapaneseGlosses;
import com.toonlira.translationgateway.domain.translation.LanguagePair;
import com.toonlira.translationgateway.domain.translation.TranslationRequest;
import com.toonlira.translationgateway.domain.translation.TranslationResponse;
import com.toonlira.translationgateway.infrastructure.json.GatewayJsonMapper;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class FreeLetteringTest {
    @Test
    void preservesThePanelAndNeighbouringEffectAroundTwoLabels() throws Exception {
        var page = RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p04.png").toFile()));
        var before = RegionChecks.copy(page);
        var path = Path.of("src/test/resources/visual-regression/corpus/ubunchu-ja-ch01-p04.json");
        var entry = GatewayJsonMapper.create().readTree(Files.readAllBytes(path)).path("regions").get(19);
        var id = UUID.randomUUID();
        var original = new TranslationRequest.Region(id, 0, entry.path("source").asText(), entry.path("kind").asText());
        var machine = new TranslationResponse.Region(id, entry.path("translation").asText());
        var selected = JapaneseGlosses.select(new TranslationRequest(UUID.randomUUID(), new LanguagePair("ja", "pt-BR"),
            List.of(original)), new TranslationResponse(List.of(machine))).regions().getFirst();
        assertThat(selected.translatedText()).isEqualTo("Mal podendo esperar");
        var request = RegionChecks.request(page, "ja", List.of(
            new RegionChecks.Text("ひゅるる", "Fiuuu", CleanBoxPainterTest.rectangle(690 / 1246., 111 / 1635., 834 / 1246., 169 / 1635.)),
            new RegionChecks.Text(original.sourceText(), selected.translatedText(), CleanBoxPainterTest.rectangle(253 / 1246., 1076 / 1635., 335 / 1246., 1178 / 1635.))));
        var result = new PageRasterPainter(new BundledRenderingFonts()).paint(page, request);
        assertThat(result).allMatch(p -> !p.overflow() && p.fontSizePx() >= 19);
        assertThat(RegionChecks.changedOutside(before, page, List.of(
            new Rectangle(689, 110, 149, 65), new Rectangle(248, 1071, 94, 111)))).isZero();
        assertThat(RegionChecks.identical(before, page, new Rectangle(832, 164, 58, 84))).isTrue();
        // The white keyline ends in this patch. All darker strokes belong to the slanted rule.
        for (int y = 155; y < 164; y++) for (int x = 718; x < 751; x++)
            if ((before.getRGB(x, y) & 255) < 231) assertThat(page.getRGB(x, y)).isEqualTo(before.getRGB(x, y));
        assertThat(RegionChecks.identical(before, page, new Rectangle(252, 1182, 90, 6))).isTrue();
    }

    @Test
    void onlyARepeatedStripOutsideSpeechIsDrawn() {
        var page = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB);
        var box = CleanBoxPainterTest.rectangle(.1, .1, .9, .3);
        var id = new UUID(0, 1);
        for (String sound : List.of("ゴトゴトゴトゴト", "パチパチパチパチッ")) {
            var request = RegionChecks.request(page, "ja", List.of(new RegionChecks.Text(sound, "Ruído", box)));
            assertThat(CaptionFilter.drawn(request, Lexicon.NONE, Map.of(id, "text_free"))).containsExactly(id);
            assertThat(CaptionFilter.drawn(request, Lexicon.NONE, Map.of(id, "text_bubble"))).isEmpty();
        }
        var request = RegionChecks.request(page, "ja", List.of(new RegionChecks.Text("アニメーション", "Animação", box)));
        assertThat(CaptionFilter.drawn(request, Lexicon.NONE, Map.of(id, "text_free"))).isEmpty();
    }

    @Test
    void brushStrokesAreSeparatedFromFineLinesButNotFromConnectedArtwork() {
        var page = new BufferedImage(200, 140, BufferedImage.TYPE_INT_ARGB);
        var g = page.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 200, 140);
            g.setColor(Color.BLACK);
            for (int x = 43; x < 160; x += 30) {
                g.fillRect(x, 44, 6, 50);
                g.fillRect(x, 44, 20, 6);
            }
            g.drawLine(27, 97, 172, 97);
        } finally {
            g.dispose();
        }
        var box = CleanBoxPainterTest.rectangle(.2, 40 / 140., .8, 100 / 140.);
        var request = RegionChecks.request(page, "ja", List.of(new RegionChecks.Text("ふわふわ", "Leve", box)));
        var region = new CleanBoxPainter().prepare(page, request).getFirst();
        var mask = FreeLettering.detect(page, region);
        assertThat(mask).isNotNull();
        var copy = RegionChecks.copy(page);
        mask.erase(copy);
        assertThat(copy.getRGB(44, 55)).isEqualTo(Color.WHITE.getRGB());
        assertThat(RegionChecks.identical(page, copy, new Rectangle(27, 96, 146, 3))).isTrue();
        assertThat(mask.intersects(new RasterPolygon.Bounds(43, 41, 48, 56), mask.room(List.of(region), 0))).isTrue();
        page.setRGB(65, 60, Color.RED.getRGB());
        assertThat(FreeLettering.detect(page, region)).isNull();
        page.setRGB(65, 60, Color.WHITE.getRGB());
        for (int y = 25; y < 45; y++) page.setRGB(45, y, Color.BLACK.getRGB());
        assertThat(FreeLettering.detect(page, region)).isNull();
    }
}
