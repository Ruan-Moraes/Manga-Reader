package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.translationgateway.domain.OcrManifest;
import com.toonlira.translationgateway.domain.layout.LayoutBox;
import com.toonlira.translationgateway.domain.layout.LayoutInterpreter;
import com.toonlira.translationgateway.domain.layout.LayoutManifest;
import com.toonlira.translationgateway.domain.layout.ReadingDirection;
import com.toonlira.translationgateway.domain.rendering.RenderManifest;
import com.toonlira.translationgateway.domain.rendering.RenderTextCounts;
import com.toonlira.translationgateway.domain.translation.JapaneseGlosses;
import com.toonlira.translationgateway.domain.translation.LanguagePair;
import com.toonlira.translationgateway.domain.translation.TranslationRequest;
import com.toonlira.translationgateway.domain.translation.TranslationResponse;
import com.toonlira.translationgateway.evaluation.CorpusOcrReplayTest;
import com.toonlira.translationgateway.infrastructure.json.GatewayJsonMapper;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Alternative inputs for two full pages. Never write these results into the frozen gallery. */
class RevisedInputsRenderTest {
    private static final Path RESOURCES = Path.of("src/test/resources");
    private static final Path CORPUS = Path.of("../../../web/apps/gateway-tester/corpus");
    private static final UUID JOB = new UUID(0, 777);

    @Test
    void selectedGlossFitsWithTheRestOfTheFrozenPage() throws Exception {
        var page = fixture("p04");
        var image = RegionChecks.copy(ImageIO.read(CORPUS.resolve(page.path("page").asText()).toFile()));
        var source = new ArrayList<TranslationRequest.Region>();
        var machine = new ArrayList<TranslationResponse.Region>();
        var kinds = new HashMap<UUID, String>();
        for (var row : page.path("regions")) {
            int index = source.size();
            var id = new UUID(0, index + 1);
            var kind = row.path("kind").asText();
            kinds.put(id, kind);
            source.add(new TranslationRequest.Region(id, index, row.path("source").asText(), kind));
            machine.add(new TranslationResponse.Region(id, row.path("translation").asText()));
        }
        var selected = JapaneseGlosses.select(new TranslationRequest(JOB, new LanguagePair("ja", "pt-BR"), source),
            new TranslationResponse(machine)).regions();
        var texts = new ArrayList<RegionChecks.Text>();
        for (int i = 0; i < source.size(); i++) {
            var polygon = new ArrayList<OcrManifest.Vertex>();
            for (var v : page.path("regions").get(i).path("polygon"))
                polygon.add(new OcrManifest.Vertex(v.get(0).asDouble(), v.get(1).asDouble()));
            if (i != 19) assertThat(selected.get(i)).isEqualTo(machine.get(i));
            texts.add(new RegionChecks.Text(source.get(i).sourceText(), selected.get(i).translatedText(), polygon));
        }
        var result = RealPageRegressionTest.render(image, "ja", texts, bubbles(page), kinds);
        assertThat(result.regions()).hasSize(26);
        assertThat(result.regions().get(19).translatedText()).isEqualTo("Mal podendo esperar");
        assertThat(result.regions().get(19).fontSizePx()).isPositive();
        check(image, result, 18, "p04", List.of());
    }

    @Test
    void currentSegmentationFitsWithSampleTranslations() throws Exception {
        var page = fixture("p06");
        var image = RegionChecks.copy(ImageIO.read(CORPUS.resolve(page.path("page").asText()).toFile()));
        var replay = CorpusOcrReplayTest.replay(RESOURCES.resolve("corpus-replay/ubunchu-ja-ch01/p06.vision.pb"), image, "ja");
        var ocr = new OcrManifest("1.0", JOB, "ja", image.getWidth(), image.getHeight(), replay.regions());
        var layout = new LayoutInterpreter().interpret(ocr, "0".repeat(64), "1".repeat(64),
            new LayoutManifest.Model("replay", "1", "2".repeat(64), "fixture", "offline"),
            ReadingDirection.rtl, List.of(), List.of(), replay.texts());
        var translations = new HashMap<String, String>();
        for (var row : page.path("regions")) {
            assertThat(translations.put(row.path("source").asText().strip(), row.path("translation").asText())).isNull();
        }
        // Test data only. Preserve literal command names and OCR fragments.
        translations.put("wgetで", "via wget");
        translations.put("あらう", "Vamos lavar");
        translations.put("ubuntu特集", "Especial sobre o Ubuntu");
        translations.put("make", "make");
        translations.put("installz", "installz");
        translations.put("72個のソフトウェア推奨アップデー", "72 atualizações de software recomendadas");
        translations.put("firefox", "firefox");
        translations.put("GStreamer ffmpe", "GStreamer ffmpe");
        translations.put("gnome-pamel", "gnome-pamel");
        translations.put("M", "M");
        translations.put("お", "Oh!");
        var texts = new ArrayList<RegionChecks.Text>();
        var kinds = new HashMap<UUID, String>();
        for (var region : replay.regions()) {
            var translation = translations.remove(region.sourceText().strip());
            assertThat(translation).as("translation for replay region %s", texts.size()).isNotBlank();
            kinds.put(new UUID(0, texts.size() + 1), layout.regionKinds().get(texts.size()).kind());
            texts.add(new RegionChecks.Text(region.sourceText(), translation, region.polygon()));
        }
        var result = RealPageRegressionTest.render(image, "ja", texts, bubbles(page), kinds);
        assertThat(result.regions()).hasSize(34);
        for (int index : List.of(8, 9, 13, 18))
            assertThat(result.regions().get(index).fontSizePx()).as("rendered region %s", index).isPositive();
        // The new OCR shortens the interjection to one kana. Only this region may fall below the relative floor.
        assertThat(result.regions().get(25).sourceText().strip()).isEqualTo("お");
        assertThat(result.regions().get(25).fontSizePx()).isGreaterThanOrEqualTo(33);
        check(image, result, 22, "p06", List.of(25));
    }

    private static JsonNode fixture(String name) throws Exception {
        return GatewayJsonMapper.create().readTree(Files.readAllBytes(
            RESOURCES.resolve("visual-regression/corpus/ubunchu-ja-ch01-" + name + ".json")));
    }

    private static List<LayoutBox> bubbles(JsonNode page) {
        var boxes = new ArrayList<LayoutBox>();
        for (var b : page.path("bubbles"))
            boxes.add(new LayoutBox(b.get(0).asDouble(), b.get(1).asDouble(), b.get(2).asDouble(), b.get(3).asDouble()));
        return boxes;
    }

    private static void check(BufferedImage image, RenderManifest result, int text, String name,
                              List<Integer> knownSmall) throws Exception {
        var dump = System.getenv("DUMP_REVISED");
        if (dump != null) ImageIO.write(image, "png", Path.of(dump, name + ".png").toFile());
        int width = image.getWidth(), height = image.getHeight();
        var counts = RenderTextCounts.of(result.regions(), width, height);
        assertThat(counts.textRegions()).isEqualTo(text);
        assertThat(counts.missing()).isZero();
        for (int i = 0; i < result.regions().size(); i++) {
            if (RenderTextCounts.of(List.of(result.regions().get(i)), width, height).small() > 0)
                assertThat(knownSmall).as("unexpected small region on %s", name).contains(i);
        }
    }
}
