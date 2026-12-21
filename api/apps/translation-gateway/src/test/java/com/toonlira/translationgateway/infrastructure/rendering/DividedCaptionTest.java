package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import com.toonlira.translationgateway.domain.rendering.RenderManifest;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class DividedCaptionTest {
    private static final BundledRenderingFonts FONTS = new BundledRenderingFonts();

    private static final Rectangle LABEL = new Rectangle(70, 50, 160, 110);

    @Test
    void preservesTheIconAndBothRulesOnAScannedScreen() throws Exception {
        var page = RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p06.png").toFile()));
        var before = RegionChecks.copy(page);
        var result = paint(page, new Rectangle(444, 474, 181, 158), "Novos arquivos disponíveis para baixar");
        assertThat(result.overflow()).isFalse();
        assertThat(RegionChecks.changedOutside(before, page, List.of(
            new Rectangle(498, 474, 117, 95), new Rectangle(444, 560, 176, 72)))).isZero();
        // Guard the whole slanted separator and the core of the curved frame, including
        // the points where source glyphs touch it. Both are inside the OCR rectangle.
        for (int x = 444; x < 609; x++) {
            double centre = 556 + (x - 444) / 10.;
            for (int y = (int) Math.ceil(centre - 2); y <= centre + 2; y++)
                assertThat(page.getRGB(x, y)).isEqualTo(before.getRGB(x, y));
        }
        for (int y = 474; y < 632; y++) {
            int edge = 624;
            while (edge > 600 && (before.getRGB(edge, y) & 255) >= 160) edge--;
            assertThat(edge).isGreaterThan(600);
            for (int x = edge - 1; x <= edge; x++)
                assertThat(page.getRGB(x, y)).isEqualTo(before.getRGB(x, y));
        }
        assertThat(page.getRGB(510, 476)).isNotEqualTo(before.getRGB(510, 476));
    }

    @Test
    void protectsAnIconAndSeparatorOnStraightWhiteRows() {
        var page = screen();
        var before = RegionChecks.copy(page);
        var result = paint(page, LABEL, "Várias opções de acesso");
        assertThat(result.overflow()).isFalse();
        assertThat(RegionChecks.changedOutside(before, page, List.of(
            new Rectangle(124, 50, 100, 57), new Rectangle(70, 116, 154, 44)))).isZero();
        assertThat(page.getRGB(126, 57)).isEqualTo(Color.WHITE.getRGB());
        assertThat(page.getRGB(78, 121)).isEqualTo(Color.WHITE.getRGB());
    }

    @Test
    void noSplitLeavesBothRowsUntouched() {
        var page = screen();
        var before = RegionChecks.copy(page);
        assertThat(paint(page, LABEL, "Opções").overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, page, List.of())).isZero();
    }

    @Test
    void colouredArtworkPreventsBothCleanupAndReconstruction() {
        var page = screen();
        page.setRGB(130, 80, Color.BLUE.getRGB());
        var before = RegionChecks.copy(page);
        assertThat(paint(page, LABEL, "Abrir opções").overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, page, List.of())).isZero();
    }

    @Test
    void interruptedRuleIsNotADivider() {
        var page = screen();
        for (int y = 110; y < 112; y++) page.setRGB(154, y, Color.WHITE.getRGB());
        var polygon = new RasterPolygon(CleanBoxPainterTest.rectangle(70 / 360., 50 / 220., 230 / 360., 160 / 220.), 360, 220);
        assertThat(DividedCaption.detect(page, polygon)).isNull();
    }

    @Test
    void adjacentOcrRegionPreventsCleanup() {
        var page = screen();
        var before = RegionChecks.copy(page);
        var request = RegionChecks.request(page, "en", List.of(
            new RegionChecks.Text("Choose an option", "Escolha uma opção",
                CleanBoxPainterTest.rectangle(70 / 360., 50 / 220., 230 / 360., 160 / 220.)),
            new RegionChecks.Text("ABC", "ABC",
                CleanBoxPainterTest.rectangle(231 / 360., 50 / 220., 255 / 360., 85 / 220.))));
        var painter = new PageRasterPainter(FONTS, (image, bounds, quad) -> {
            throw new AssertionError("Neighbour too close to safely clean the frame");
        });
        var result = painter.paint(page, request.withCaptionHints(Set.of(new UUID(0, 1))));
        assertThat(result.getFirst().overflow()).isTrue();
        assertThat(RegionChecks.changedOutside(before, page, List.of())).isZero();
    }

    private static BufferedImage screen() {
        var page = new BufferedImage(360, 220, BufferedImage.TYPE_INT_ARGB);
        var g = page.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 360, 220);
            g.setColor(Color.BLACK);
            g.drawOval(73, 59, 42, 42);
            g.fillRect(60, 110, 166, 2);
            g.fillRect(224, 40, 2, 140);
            for (int x = 125; x < 218; x += 12) g.fillRect(x, 56, 4, 42);
            for (int x = 78; x < 218; x += 12) g.fillRect(x, 120, 4, 32);
        } finally {
            g.dispose();
        }
        return page;
    }

    private static RenderManifest.Placement paint(
            BufferedImage page, Rectangle box, String translation) {
        double w = page.getWidth(), h = page.getHeight();
        var polygon = CleanBoxPainterTest.rectangle(box.x / w, box.y / h, box.getMaxX() / w, box.getMaxY() / h);
        var request = RegionChecks.request(page, "en", List.of(
            new RegionChecks.Text("New files ready to download", translation, polygon)));
        var painter = new PageRasterPainter(FONTS, (image, bounds, quad) -> {
            throw new AssertionError("The full OCR rectangle includes protected artwork");
        });
        return painter.paint(page, request.withCaptionHints(Set.of(new UUID(0, 1)))).getFirst();
    }
}
