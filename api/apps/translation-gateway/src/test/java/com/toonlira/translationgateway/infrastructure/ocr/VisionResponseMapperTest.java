package com.toonlira.translationgateway.infrastructure.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.vision.v1.AnnotateImageResponse;
import com.google.cloud.vision.v1.BatchAnnotateImagesResponse;
import com.google.cloud.vision.v1.Block;
import com.google.cloud.vision.v1.BoundingPoly;
import com.google.cloud.vision.v1.Page;
import com.google.cloud.vision.v1.Paragraph;
import com.google.cloud.vision.v1.Symbol;
import com.google.cloud.vision.v1.TextAnnotation;
import com.google.cloud.vision.v1.TextAnnotation.DetectedBreak;
import com.google.cloud.vision.v1.TextAnnotation.DetectedBreak.BreakType;
import com.google.cloud.vision.v1.TextAnnotation.TextProperty;
import com.google.cloud.vision.v1.Vertex;
import com.google.cloud.vision.v1.Word;
import com.toonlira.translationgateway.application.port.OcrPort;
import com.toonlira.translationgateway.domain.GatewayErrorCode;
import com.toonlira.translationgateway.domain.GatewayException;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.UUID;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VisionResponseMapperTest {
    static final OcrPort.Command COMMAND = new OcrPort.Command("private/originals/fixture", "ja",
        UUID.fromString("53c5d868-5988-48a8-b139-c83888df321b"), 100, 200);

    private static final VisionResponseMapper.Context CONTEXT = new VisionResponseMapper.Context(COMMAND.jobRef(), COMMAND.widthPx(), COMMAND.heightPx());

    @ParameterizedTest
    @CsvSource({"ja,ja", "en,en", "es,es", "ko,ko", "zh-Hans,zh-Hans", "zh-Hant,zh-Hant", "pt-BR,pt"})
    void mapsOnlyExplicitHints(String language, String hint) {
        assertThat(VisionOcrAdapter.languageHint(language)).isEqualTo(hint);
    }

    @Test
    void removesOnlyADoubtfulLeadingFrameAndRebuildsWordAndRegionTogether() {
        var image = new BufferedImage(100, 200, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 100, 200);
            g.setColor(Color.BLACK);
            g.fillRect(0, 50, 100, 3);
            g.fillRect(16, 29, 2, 21);
            g.drawLine(16, 26, 7, 18);
            g.drawLine(17, 26, 28, 18);
            for (int x = 34; x < 88; x += 14) g.fillRect(x, 30, 6, 20);
        } finally {
            g.dispose();
        }
        var mapper = new VisionResponseMapper();
        var raw = framedWord(.59f);
        var corrected = mapper.mapParagraphs(raw, CONTEXT, image).getFirst();
        assertThat(corrected.region().sourceText()).isEqualTo("nova");
        assertThat(corrected.words().getFirst().text()).isEqualTo("nova");
        assertThat(corrected.words().getFirst().polygon()).isEqualTo(corrected.region().polygon());
        assertThat(corrected.region().polygon().getFirst().x()).isEqualTo(.30);
        var unchanged = mapper.mapParagraphs(raw, CONTEXT).getFirst();
        assertThat(unchanged.region().sourceText()).isEqualTo("xnova");
        assertThat(corrected.region().id()).isEqualTo(unchanged.region().id());
        for (float confidence : new float[]{0, .98f}) {
            assertThat(mapper.mapParagraphs(framedWord(confidence), CONTEXT, image).getFirst().region().sourceText())
                .isEqualTo("xnova");
        }
        for (int y = 26; y < 29; y++) image.setRGB(16, y, Color.BLACK.getRGB());
        assertThat(mapper.mapParagraphs(raw, CONTEXT, image)).containsExactly(unchanged);
        for (int y = 27; y < 29; y++) image.setRGB(16, y, Color.WHITE.getRGB());
        // A crossbar inside the doubtful character is evidence of a real glyph.
        for (int x = 11; x < 24; x++) image.setRGB(x, 40, Color.BLACK.getRGB());
        assertThat(mapper.mapParagraphs(raw, CONTEXT, image)).containsExactly(unchanged);
    }

    private BatchAnnotateImagesResponse framedWord(float confidence) {
        var word = Word.newBuilder().setBoundingBox(box(10, 20, 86, 50)).setConfidence(.88f);
        word.addSymbols(Symbol.newBuilder().setText("x").setConfidence(confidence).setBoundingBox(box(10, 20, 30, 50)));
        int left = 30;
        for (var letter : "nova".split("")) {
            word.addSymbols(Symbol.newBuilder().setText(letter).setConfidence(.96f).setBoundingBox(box(left, 20, left + 14, 50)));
            left += 14;
        }
        return response(Paragraph.newBuilder().setBoundingBox(word.getBoundingBox()).addWords(word).build());
    }

    @Test
    void separatesOneWordSpanningAGutterWithoutInventingCharacters() {
        var word = Word.newBuilder().setBoundingBox(box(5, 8, 85, 22)).setConfidence(.91f);
        for (int x : new int[]{5, 15, 65, 75})
            word.addSymbols(Symbol.newBuilder().setText(x < 50 ? "a" : "b").setBoundingBox(box(x, 8, x + 10, 22)));
        var paragraph = Paragraph.newBuilder().setBoundingBox(word.getBoundingBox()).addWords(word).build();
        var mapper = new VisionResponseMapper();
        var parts = mapper.mapParagraphs(response(paragraph), CONTEXT);
        assertThat(parts).hasSize(2).isEqualTo(mapper.mapParagraphs(response(paragraph), CONTEXT));
        assertThat(parts.getFirst().region().sourceText()).isEqualTo("aa");
        assertThat(parts.getLast().region().sourceText()).isEqualTo("bb");
        assertThat(parts.getFirst().region().polygon().get(1).x()).isEqualTo(.25);
        assertThat(parts.getLast().region().polygon().getFirst().x()).isEqualTo(.65);
        assertThat(parts.getLast().region().readingOrder()).isOne();
        assertThat(parts.getFirst().region().id()).isNotEqualTo(parts.getLast().region().id());
        assertThat(parts.getLast().words().getFirst().confidence()).isEqualTo((double) .91f);

        var full = new Paragraph[1024];
        full[0] = paragraph;
        for (int i = 1; i < full.length; i++) full[i] = paragraph("item" + i, box(0, 30, 20, 50));
        var retained = mapper.mapParagraphs(response(full), CONTEXT);
        assertThat(retained).hasSize(full.length);
        assertThat(retained.getFirst().region().sourceText()).isEqualTo("aabb");
        assertThat(retained.getLast().region().sourceText()).isEqualTo("item1023");
    }

    @Test
    void ordinarySpacingMissingGeometryAndDifferentBaselinesAreNotGutters() {
        for (var third : new BoundingPoly[]{box(30, 8, 40, 22), box(65, 28, 75, 42), BoundingPoly.getDefaultInstance()}) {
            var word = Word.newBuilder().setBoundingBox(box(5, 8, 85, 42));
            for (var bounds : new BoundingPoly[]{box(5, 8, 15, 22), box(15, 8, 25, 22), third, box(75, 8, 85, 22)})
                word.addSymbols(Symbol.newBuilder().setText("A").setBoundingBox(bounds));
            var paragraph = Paragraph.newBuilder().setBoundingBox(word.getBoundingBox()).addWords(word).build();
            var parts = new VisionResponseMapper().mapParagraphs(response(paragraph), CONTEXT);
            assertThat(parts).hasSize(1);
            assertThat(parts.getFirst().region().sourceText()).isEqualTo("AAAA");
        }
    }

    @Test
    void rejectsUnknownLanguage() {
        assertThatThrownBy(() -> VisionOcrAdapter.languageHint("auto")).isInstanceOf(GatewayException.class);
    }

    @Test
    void preservesProviderOrderAndStableIdsForHorizontalAndVerticalCjk() {
        var response = response(paragraph("日本語", box(70, 10, 90, 180)), paragraph("Hello", box(0, 0, 60, 20)));
        var mapper = new VisionResponseMapper();
        var regions = mapper.map(response, CONTEXT);
        assertThat(regions).hasSize(2).isEqualTo(mapper.map(response, CONTEXT));
        assertThat(regions.getFirst().sourceText()).isEqualTo("日本語");
        assertThat(regions.getFirst().readingOrder()).isZero();
        assertThat(regions.getFirst().polygon().getFirst().x()).isEqualTo(0.7);
        assertThat(regions.getFirst().polygon().getFirst().y()).isEqualTo(0.05);
    }

    @Test
    void filtersIsolatedInvalidAndDuplicateParagraphsAndReindexes() {
        var valid = paragraph("same", box(0, 0, 10, 10));
        var regions = new VisionResponseMapper().map(response(paragraph("bad", box(-1, 0, 10, 10)), valid, valid), CONTEXT);
        assertThat(regions).hasSize(1);
        assertThat(regions.getFirst().readingOrder()).isZero();
    }

    @Test
    void acceptsEmptyPageButRejectsTextWithoutUsableRegions() {
        assertThat(new VisionResponseMapper().map(response(), CONTEXT)).isEmpty();
        assertInvalid(response(paragraph("text", BoundingPoly.getDefaultInstance())));
        var textOnly = AnnotateImageResponse.newBuilder().setFullTextAnnotation(TextAnnotation.newBuilder().setText("orphan"));
        assertInvalid(BatchAnnotateImagesResponse.newBuilder().addResponses(textOnly).build());
    }

    @Test
    void preservesDeclaredBreaksPrefixesAndNoHeuristicCjkSpacing() {
        var word = Word.newBuilder().addSymbols(symbol("日", BreakType.UNKNOWN, false))
            .addSymbols(symbol("本", BreakType.SPACE, false))
            .addSymbols(symbol("a", BreakType.SURE_SPACE, true))
            .addSymbols(symbol("b", BreakType.EOL_SURE_SPACE, false))
            .addSymbols(symbol("c", BreakType.HYPHEN, false))
            .addSymbols(symbol("d", BreakType.LINE_BREAK, false));
        var paragraph = Paragraph.newBuilder().setBoundingBox(box(0, 0, 90, 90)).addWords(word)
            .addWords(Word.newBuilder().addSymbols(Symbol.newBuilder().setText("文")))
            .addWords(Word.newBuilder().addSymbols(Symbol.newBuilder().setText("字"))).build();
        var mapped = new VisionResponseMapper().map(response(paragraph), CONTEXT);
        assertThat(mapped.getFirst().sourceText()).isEqualTo("日本  ab\nc-\nd\n文字");
    }

    @Test
    void rejectsNonConvexGeometryAndRawResponseOrAggregateOverflow() {
        var crossing = BoundingPoly.newBuilder().addVertices(Vertex.newBuilder().setX(0).setY(0))
            .addVertices(Vertex.newBuilder().setX(10).setY(10)).addVertices(Vertex.newBuilder().setX(0).setY(10))
            .addVertices(Vertex.newBuilder().setX(10).setY(0)).build();
        assertInvalid(response(paragraph("bad", crossing)));
        var many = new Paragraph[65];
        Arrays.fill(many, paragraph("x".repeat(4096), box(0, 0, 10, 10)));
        assertInvalid(response(many));
        assertInvalid(BatchAnnotateImagesResponse.newBuilder().addResponses(AnnotateImageResponse.newBuilder()
            .setFullTextAnnotation(TextAnnotation.newBuilder().setText("x".repeat(4 * 1048576 + 1)))).build());
        assertInvalid(BatchAnnotateImagesResponse.getDefaultInstance());
    }

    private Symbol symbol(String text, BreakType type, boolean prefix) {
        return Symbol.newBuilder().setText(text).setProperty(TextProperty.newBuilder()
            .setDetectedBreak(DetectedBreak.newBuilder().setType(type).setIsPrefix(prefix))).build();
    }

    @Test
    void rejectsInconsistentPagesAndAllLimitsWithoutTruncation() {
        var annotation = TextAnnotation.newBuilder().addPages(Page.newBuilder().setWidth(99).setHeight(200));
        assertInvalid(BatchAnnotateImagesResponse.newBuilder().addResponses(AnnotateImageResponse.newBuilder().setFullTextAnnotation(annotation)).build());
        annotation.clearPages().addPages(Page.newBuilder().setWidth(100).setHeight(200)).addPages(Page.getDefaultInstance());
        assertInvalid(BatchAnnotateImagesResponse.newBuilder().addResponses(AnnotateImageResponse.newBuilder().setFullTextAnnotation(annotation)).build());
        assertInvalid(response(paragraph("x".repeat(4097), box(0, 0, 10, 10))));
        var paragraphs = new Paragraph[1025];
        Arrays.fill(paragraphs, paragraph("x", box(0, 0, 10, 10)));
        assertInvalid(response(paragraphs));
    }

    static BatchAnnotateImagesResponse response(Paragraph... paragraphs) {
        var block = Block.newBuilder();
        for (var paragraph : paragraphs) block.addParagraphs(paragraph);
        return BatchAnnotateImagesResponse.newBuilder().addResponses(AnnotateImageResponse.newBuilder()
            .setFullTextAnnotation(TextAnnotation.newBuilder().addPages(Page.newBuilder()
                .setWidth(100).setHeight(200).addBlocks(block)))).build();
    }

    @Test
    void wordSlicesRebuildTheParagraphTextAndKeepTheirOwnBoxes() {
        var space = com.google.cloud.vision.v1.TextAnnotation.TextProperty.newBuilder().setDetectedBreak(
            com.google.cloud.vision.v1.TextAnnotation.DetectedBreak.newBuilder()
                .setType(com.google.cloud.vision.v1.TextAnnotation.DetectedBreak.BreakType.SPACE));
        var first = Word.newBuilder().setBoundingBox(box(0, 0, 20, 10));
        "YOU".codePoints().forEach(point -> first.addSymbols(Symbol.newBuilder().setText(new String(Character.toChars(point)))));
        first.setSymbols(2, first.getSymbols(2).toBuilder().setProperty(space));
        var second = Word.newBuilder().setBoundingBox(box(30, 0, 60, 10));
        "clatter".codePoints().forEach(point -> second.addSymbols(Symbol.newBuilder().setText(new String(Character.toChars(point)))));
        var paragraph = Paragraph.newBuilder().setBoundingBox(box(0, 0, 60, 10)).addWords(first).addWords(second).build();
        var mapped = new VisionResponseMapper().mapParagraphs(response(paragraph), CONTEXT).getFirst();
        assertThat(mapped.region().sourceText()).isEqualTo("YOU clatter");
        assertThat(mapped.words()).extracting(com.toonlira.translationgateway.domain.OcrParagraph.Word::text)
            .containsExactly("YOU ", "clatter");
        assertThat(mapped.words().get(1).polygon().getFirst().x()).isEqualTo(0.3);
        assertThat(mapped.words().get(0).confidence()).isNaN(); // Vision sends 0 when it has no confidence
        var sure = paragraph.toBuilder().setWords(0, paragraph.getWords(0).toBuilder().setConfidence(.42f)).build();
        assertThat(new VisionResponseMapper().mapParagraphs(response(sure), CONTEXT).getFirst().words().getFirst().confidence())
            .isCloseTo(.42, org.assertj.core.data.Offset.offset(1e-6));
    }

    static Paragraph paragraph(String text, BoundingPoly box) {
        var word = Word.newBuilder();
        text.codePoints().forEach(point -> word.addSymbols(Symbol.newBuilder().setText(new String(Character.toChars(point)))));
        return Paragraph.newBuilder().setBoundingBox(box).addWords(word).build();
    }

    static BoundingPoly box(int left, int top, int right, int bottom) {
        return BoundingPoly.newBuilder().addVertices(Vertex.newBuilder().setX(left).setY(top))
            .addVertices(Vertex.newBuilder().setX(right).setY(top)).addVertices(Vertex.newBuilder().setX(right).setY(bottom))
            .addVertices(Vertex.newBuilder().setX(left).setY(bottom)).build();
    }

    private void assertInvalid(BatchAnnotateImagesResponse response) {
        assertThatThrownBy(() -> new VisionResponseMapper().map(response, CONTEXT)).isInstanceOf(GatewayException.class)
            .extracting("code").isEqualTo(GatewayErrorCode.OCR_INVALID_RESPONSE);
    }
}
