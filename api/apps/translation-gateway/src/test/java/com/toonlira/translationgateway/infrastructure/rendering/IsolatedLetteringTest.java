package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.translationgateway.domain.rendering.RenderRequest;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IsolatedLetteringTest {
    private final PageRasterPainter painter = new PageRasterPainter(new BundledRenderingFonts());
    private final RenderRequest request =
        PageRasterPainterTest.request("pt-BR", "Eco!",
            CleanBoxPainterTest.rectangle(120 / 360.0, 80 / 220.0, 210 / 360.0, 110 / 220.0), "Echo!");

    @Test
    void isolatedStrokesOnLightBandsCanBeReplacedWithoutFillingTheBox() {
        var image = label();
        var before = RegionChecks.copy(image);
        var result = painter.paint(image, request).getFirst();
        assertThat(result.overflow()).isFalse();
        assertThat(image.getRGB(126, 85)).isNotEqualTo(0xff000000);
        assertThat(RegionChecks.changedOutside(before, image, List.of(new Rectangle(120, 80, 90, 30)))).isZero();
    }

    @Test
    void segmentationAlonePreservesThePaperBetweenTheLetters() {
        var image = label();
        var before = RegionChecks.copy(image);
        var region = new CleanBoxPainter().prepare(image, request).getFirst();
        assertThat(IsolatedLettering.erase(image, region)).isTrue();
        assertThat(image.getRGB(126, 85)).isEqualTo(0xffffffff);
        assertThat(RegionChecks.identical(before, image, new Rectangle(138, 80, 6, 30))).isTrue();
    }

    @Test
    void aStrokeConnectedToTheDrawingRejectsTheEntireReplacement() {
        var image = label();
        for (int y = 50; y < 90; y++) image.setRGB(126, y, 0xff000000);
        var before = RegionChecks.copy(image);
        assertThat(painter.paint(image, request).getFirst().overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    @Test
    void deliberatelyKeptLetteringIsNeverSegmented() {
        var image = label();
        var before = RegionChecks.copy(image);
        var kept = request.withDrawnHints(Set.of(request.regions().getFirst().id()));
        assertThat(painter.paint(image, kept).getFirst().kept()).isTrue();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    @Test
    void aNeighbourInTheCleaningMarginBlocksSegmentation() {
        var image = label();
        var before = RegionChecks.copy(image);
        var adjacent = CleanBoxPainterTest.rectangle(212 / 360.0, 80 / 220.0, 250 / 360.0, 110 / 220.0);
        var pair = RegionChecks.request(image, "en", List.of(
            new RegionChecks.Text("Echo!", "Eco!", request.regions().getFirst().polygon()),
            new RegionChecks.Text("123", "123", adjacent)));
        assertThat(painter.paint(image, pair).getFirst().overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    @Test
    void aTranslationThatDoesNotFitCannotEraseStrokes() {
        var image = label();
        var before = RegionChecks.copy(image);
        var longWord = PageRasterPainterTest.request("pt-BR", "Extraordinariamente".repeat(4),
            request.regions().getFirst().polygon(), "Echo!");
        assertThat(painter.paint(image, longWord).getFirst().overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    @Test
    void colouredArtworkIsNotBlackLettering() {
        var image = label();
        for (int y = 82; y < 108; y++) for (int x = 120; x < 210; x++)
            if (image.getRGB(x, y) == 0xff000000) image.setRGB(x, y, 0xff203085);
        var before = RegionChecks.copy(image);
        var region = new CleanBoxPainter().prepare(image, request).getFirst();
        assertThat(IsolatedLettering.erase(image, region)).isFalse();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    private static BufferedImage label() {
        var image = CleanBoxPainterTest.fixture(360, 220, 0xffbbbbbb);
        for (int left = 122; left < 210; left += 22) {
            for (int y = 50; y < 140; y++) for (int x = left; x < left + 14; x++)
                image.setRGB(x, y, x >= left + 4 && x < left + 10 && y >= 82 && y < 108 ? 0xff000000 : 0xffffffff);
        }
        return image;
    }
}
