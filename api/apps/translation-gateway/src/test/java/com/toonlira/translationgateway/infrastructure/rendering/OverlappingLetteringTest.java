package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class OverlappingLetteringTest {
    private final PageRasterPainter painter = new PageRasterPainter(new BundledRenderingFonts());

    @Test
    void repeatedKanaLeaveTheCrossingContourAndLowerMarksIntact() throws Exception {
        var page = RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p06.png").toFile()));
        var before = RegionChecks.copy(page);
        double w = page.getWidth(), h = page.getHeight();
        var label = new RegionChecks.Text("あらう", "Ah, ah!", CleanBoxPainterTest.rectangle(780 / w, 111 / h, 837 / w, 161 / h));
        var result = painter.paint(page, RegionChecks.request(page, "ja", List.of(label)));
        assertThat(result.getFirst().fontSizePx()).isPositive();
        assertThat(RegionChecks.identical(before, page, new Rectangle(780, 146, 25, 30))).isTrue();
        assertThat(RegionChecks.identical(before, page, new Rectangle(780, 171, 92, 42))).isTrue();
        for (int y = 139; y < 171; y++) for (int x = 815; x < 844; x++)
            assertThat(page.getRGB(x, y) & 255).as("residual ink at %s,%s", x, y).isGreaterThan(225);
        // The outer hair contour continues through the contact.
        for (int y = 160; y < 171; y++) {
            int x = 800;
            while (x < 814 && (before.getRGB(x, y) & 255) >= 128) x++;
            assertThat(x).isLessThan(814);
            for (int dx = 0; dx < 3; dx++) assertThat(page.getRGB(x + dx, y)).isEqualTo(before.getRGB(x + dx, y));
        }
    }

    @Test
    void competingRegionOrBrokenContourProtectsTheLowerRow() throws Exception {
        var original = RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p06.png").toFile()));
        double w = original.getWidth(), h = original.getHeight();
        var label = new RegionChecks.Text("あらう", "Ah, ah!", CleanBoxPainterTest.rectangle(780 / w, 111 / h, 837 / w, 161 / h));
        var neighbour = new RegionChecks.Text("A", "A", CleanBoxPainterTest.rectangle(843 / w, 148 / h, 854 / w, 164 / h));
        var reserved = RegionChecks.copy(original);
        var result = painter.paint(reserved, RegionChecks.request(reserved, "ja", List.of(label, neighbour)));
        assertThat(result.getFirst().fontSizePx()).isPositive();
        var lower = new Rectangle(805, 145, 38, 26);
        assertThat(RegionChecks.identical(original, reserved, lower)).isTrue();

        for (var cut : List.of(new Rectangle(797, 157, 10, 2), new Rectangle(829, 141, 15, 24))) {
            var page = RegionChecks.copy(original);
            for (int y = cut.y; y < cut.y + cut.height; y++)
                for (int x = cut.x; x < cut.x + cut.width; x++) page.setRGB(x, y, Color.WHITE.getRGB());
            var before = RegionChecks.copy(page);
            var placements = painter.paint(page, RegionChecks.request(page, "ja", List.of(label)));
            assertThat(placements.getFirst().fontSizePx()).isPositive();
            assertThat(RegionChecks.identical(before, page, lower)).isTrue();
        }
    }

    @Test
    void twoShortLabelsShareTheirLowerEdgeWithArtwork() throws Exception {
        var page = RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p06.png").toFile()));
        var before = RegionChecks.copy(page);
        double w = page.getWidth(), h = page.getHeight();
        var request = RegionChecks.request(page, "en", List.of(
            new RegionChecks.Text("Watch", "Olhe aqui", CleanBoxPainterTest.rectangle(590 / w, 114 / h, 736 / w, 170 / h)),
            new RegionChecks.Text("Oh!", "Ei...", CleanBoxPainterTest.rectangle(780 / w, 111 / h, 837 / w, 161 / h))));
        var result = painter.paint(page, request);
        assertThat(result).allMatch(p -> !p.overflow() && !p.kept());
        assertThat(RegionChecks.changedOutside(before, page, List.of(
            new Rectangle(590, 114, 146, 60), new Rectangle(780, 111, 57, 35)))).isZero();
        assertThat(RegionChecks.identical(before, page, new Rectangle(692, 152, 86, 133))).isTrue();
        assertThat(RegionChecks.identical(before, page, new Rectangle(808, 146, 41, 61))).isTrue();
        assertThat(RegionChecks.identical(before, page, new Rectangle(580, 175, 110, 39))).isTrue();
    }

    @Test
    void diagonallyTouchingInkIsSeparatedWithoutErasingTheDrawing() {
        var image = sample();
        var before = RegionChecks.copy(image);
        var mask = detect(image);
        assertThat(mask).isNotNull();
        assertThat(mask.room().bottom()).isLessThan(56);
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
        mask.erase(image);
        assertThat(RegionChecks.identical(before, image, new Rectangle(0, 56, 160, 64))).isTrue();
        assertThat(image.getRGB(26, 37)).isEqualTo(Color.WHITE.getRGB());
        assertThat(image.getRGB(111, 43)).isEqualTo(Color.WHITE.getRGB());
    }

    @Test
    void continuousStrokeFromGlyphToArtRejectsTheWholeMask() {
        var image = sample();
        image.setRGB(30, 55, Color.BLACK.getRGB());
        var before = RegionChecks.copy(image);
        assertThat(detect(image)).isNull();
        assertThat(RegionChecks.changedOutside(before, image, List.of())).isZero();
    }

    @Test
    void aSecondRowOfDetachedLettersIsAmbiguous() {
        var image = sample();
        for (int y = 61; y < 69; y++) for (int x = 73; x < 81; x++)
            image.setRGB(x, y, Color.BLACK.getRGB());
        assertThat(detect(image)).isNull();
    }

    @Test
    void colouredOrTransparentPaperIsNeverWhitened() {
        var image = sample();
        image.setRGB(38, 43, Color.RED.getRGB());
        assertThat(detect(image)).isNull();
        image.setRGB(38, 43, 0x00ffffff);
        assertThat(detect(image)).isNull();
    }

    @Test
    void noRoomForTheTranslationLeavesThePageIntact() throws Exception {
        var page = RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p06.png").toFile()));
        var before = RegionChecks.copy(page);
        double w = page.getWidth(), h = page.getHeight();
        var request = RegionChecks.request(page, "en", List.of(new RegionChecks.Text("Watch",
            "Ininterruptamente".repeat(5), CleanBoxPainterTest.rectangle(590 / w, 114 / h, 736 / w, 170 / h))));
        assertThat(painter.paint(page, request).getFirst().overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, page, List.of())).isZero();
    }

    private static OverlappingLettering detect(BufferedImage image) {
        var polygon = new RasterPolygon(CleanBoxPainterTest.rectangle(20 / 160., 30 / 120., 120 / 160., 74 / 120.), 160, 120);
        return OverlappingLettering.detect(image, polygon, 40);
    }

    private static BufferedImage sample() {
        var image = new BufferedImage(160, 120, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 160, 120);
            g.setColor(Color.BLACK);
            g.fillRect(24, 32, 6, 24);
            g.fillRect(64, 34, 7, 20);
            g.fillRect(108, 35, 6, 19);
            g.fillRect(30, 56, 6, 42);
        } finally {
            g.dispose();
        }
        return image;
    }
}
