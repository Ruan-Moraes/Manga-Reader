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
        renderGlossPage(null);
    }

    @Test
    void separateHandwrittenNoteSurvivesOverflow() throws Exception {
        renderGlossPage("Uma tradução extensa demais para caber na pequena anotação manuscrita");
    }

    @Test
    void separateHandwrittenNoteFitsAboveCurvedBorder() throws Exception {
        renderGlossPage("Instalar");
    }

    private static void renderGlossPage(String note) throws Exception {
        boolean separateNote = note != null;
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
        if (separateNote) {
            // Manual transcription for the offline proof only. The captured OCR omitted the note.
            var row = texts.get(23);
            int w = image.getWidth(), h = image.getHeight();
            texts.set(23, new RegionChecks.Text(row.source(), row.translation(),
                CleanBoxPainterTest.rectangle(409.0/w, 1258.0/h, 506.0/w, 1429.0/h)));
            texts.add(new RegionChecks.Text("インストール", note,
                CleanBoxPainterTest.rectangle(416.0/w, 1429.0/h, 507.0/w, 1458.0/h)));
            kinds.put(new UUID(0, texts.size()), "text_bubble");
        }
        var original = separateNote ? RegionChecks.copy(image) : null;
        var result = RealPageRegressionTest.render(image, "ja", texts, bubbles(page), kinds);
        assertThat(result.regions()).hasSize(separateNote ? 27 : 26);
        assertThat(result.regions().get(19).translatedText()).isEqualTo("Mal podendo esperar");
        assertThat(result.regions().get(19).fontSizePx()).isPositive();
        if (separateNote) {
            assertThat(result.regions().get(23).fontSizePx()).isPositive();
            if ("Instalar".equals(note)) {
                assertThat(result.regions().get(26).fontSizePx()).isGreaterThanOrEqualTo(20);
                assertThat(RegionChecks.identical(original, image, new java.awt.Rectangle(416, 1457, 91, 8)))
                    .as("lower balloon edge").isTrue();
                check(image, result, 19, "p04-note");
                return;
            }
            assertThat(result.regions().get(26).overflow()).isTrue();
            var area = RegionChecks.bounds(texts.get(26).polygon(), image.getWidth(), image.getHeight());
            assertThat(RegionChecks.identical(original, image, area)).as("untranslated note").isTrue();
            check(image, result, new RenderTextCounts(19, 1, 0), "p04-note-overflow");
        } else {
            check(image, result, 18, "p04");
        }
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
        // The drawing suggests repeated hesitation. This sample tests fit, not the uncertain OCR reading.
        translations.put("あらう", "Ah, ah!");
        translations.put("ubuntu特集", "Especial sobre o Ubuntu");
        translations.put("make", "make");
        translations.put("installz", "installz");
        translations.put("72個のソフトウェア推奨アップデー", "72 atualizações de software recomendadas");
        translations.put("firefox", "firefox");
        translations.put("GStreamer ffmpe", "GStreamer ffmpe");
        translations.put("gnome-pamel", "gnome-pamel");
        translations.put("M", "M");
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
        assertThat(result.regions().get(25).sourceText().strip()).isEqualTo("おー");
        assertThat(result.regions().get(25).fontSizePx()).isGreaterThanOrEqualTo(33);
        check(image, result, 22, "p06");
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

    private static void check(BufferedImage image, RenderManifest result, int text, String name) throws Exception {
        check(image, result, new RenderTextCounts(text, 0, 0), name);
    }

    private static void check(BufferedImage image, RenderManifest result, RenderTextCounts expected, String name) throws Exception {
        var dump = System.getenv("DUMP_REVISED");
        if (dump != null) ImageIO.write(image, "png", Path.of(dump, name + ".png").toFile());
        int width = image.getWidth(), height = image.getHeight();
        var counts = RenderTextCounts.of(result.regions(), width, height);
        assertThat(counts).isEqualTo(expected);
    }
}
