package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.translationgateway.domain.layout.LayoutBox;
import com.toonlira.translationgateway.domain.rendering.RenderRequest;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

class SteppedCaptionTest {
    private final PageRasterPainter painter = new PageRasterPainter(new BundledRenderingFonts());
    private final RenderRequest request =
        PageRasterPainterTest.request("pt-BR", "Todos correram para se proteger da chuva.",
            CleanBoxPainterTest.rectangle(100 / 360., 80 / 220., 190 / 360., 110 / 220.), "They ran\nfor cover!")
            .withBubbles(List.of(new LayoutBox(.23, .30, .56, .55)));

    @Test
    void keepsTheStepAndTheArtworkBehindIt() {
        var image = caption();
        var before = RegionChecks.copy(image);
        var region = new CleanBoxPainter().prepare(image, request).getFirst();
        assertThat(SteppedCaption.detect(image, region)).isNotNull();
        var placement = painter.paint(image, request).getFirst();
        assertThat(placement.overflow()).isFalse();
        assertThat(placement.fontSizePx()).isGreaterThanOrEqualTo(8);
        assertThat(RegionChecks.changedOutside(before, image, List.of(
            new Rectangle(100, 80, 90, 16), new Rectangle(100, 96, 69, 14)))).isZero();
    }

    @Test
    void noTopRuleLeavesThePageUntouched() {
        var image = caption();
        for (int x = 96; x <= 192; x++) image.setRGB(x, 76, 0xfffaf0cf);
        var before = RegionChecks.copy(image);
        var region = new CleanBoxPainter().prepare(image, request).getFirst();
        assertThat(SteppedCaption.detect(image, region)).isNull();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    @Test
    void saturatedDrawingInsideTheWritingAreaBlocksCleanup() {
        var image = caption();
        image.setRGB(110, 84, 0xff0000ff);
        var region = new CleanBoxPainter().prepare(image, request).getFirst();
        assertThat(SteppedCaption.detect(image, region)).isNull();
    }

    @Test
    void nearbyTextPreventsTheFallbackFromClearingEitherRegion() {
        var image = caption();
        var neighbour = CleanBoxPainterTest.rectangle(191 / 360., 80 / 220., 218 / 360., 110 / 220.);
        var pair = RegionChecks.request(image, "en", List.of(
            new RegionChecks.Text("They ran for cover!", "Todos correram para se proteger da chuva.",
                request.regions().getFirst().polygon()),
            new RegionChecks.Text("123", "123", neighbour))).withBubbles(request.bubbles());
        var before = RegionChecks.copy(image);
        assertThat(painter.paint(image, pair).getFirst().overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    private static BufferedImage caption() {
        var image = CleanBoxPainterTest.fixture(360, 220, 0xfffaf0cf);
        var g = image.createGraphics();
        try {
            g.setColor(java.awt.Color.BLACK);
            g.drawLine(96, 76, 192, 76);
            g.drawLine(98, 77, 98, 112);
            g.drawLine(98, 112, 169, 112);
            g.drawLine(192, 77, 192, 96);
            g.drawLine(169, 96, 192, 96);
            g.drawLine(169, 96, 169, 112);
            for (int x = 99; x < 188; x += 9) {
                g.fillRect(x, 82, 4, 11);
                if (x < 165) g.fillRect(x, 98, 4, 10);
            }
            g.setColor(java.awt.Color.BLUE);
            g.fillRect(170, 97, 24, 16);
        } finally { g.dispose(); }
        return image;
    }
}
