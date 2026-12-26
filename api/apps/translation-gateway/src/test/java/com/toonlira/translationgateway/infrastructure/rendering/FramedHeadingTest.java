package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class FramedHeadingTest {
    @Test
    void lettersRestingOnAPanelRuleLeaveTheFrameAndUpperCornersUntouched() throws Exception {
        var page = RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p06.png").toFile()));
        var before = RegionChecks.copy(page);
        var polygon = CleanBoxPainterTest.rectangle(423. / page.getWidth(), 327. / page.getHeight(),
            574. / page.getWidth(), 357. / page.getHeight());
        var request = RegionChecks.request(page, "en", List.of(new RegionChecks.Text("Autumn issue", "Edição especial", polygon)));
        var result = new PageRasterPainter(new BundledRenderingFonts()).paint(page, request).getFirst();
        assertThat(result.overflow()).isFalse();
        assertThat(RegionChecks.changedOutside(before, page, List.of(new Rectangle(423, 327, 155, 29)))).isZero();
        assertThat(RegionChecks.identical(before, page, new Rectangle(420, 326, 15, 10))).isTrue();
        assertThat(RegionChecks.identical(before, page, new Rectangle(566, 324, 16, 6))).isTrue();
        assertThat(page.getRGB(577, 352)).isEqualTo(Color.WHITE.getRGB());
    }

    @Test
    void protectsTheFrameWhenRemovingLettersThatTouchTheRule() {
        var page = sample();
        var before = RegionChecks.copy(page);
        var heading = detect(page);
        assertThat(heading).isNotNull();
        heading.erase(page);
        assertThat(RegionChecks.changedOutside(before, page, List.of(new Rectangle(44, 33, 114, 17)))).isZero();
        assertThat(page.getRGB(44, 49)).isEqualTo(Color.WHITE.getRGB());
    }

    @Test
    void brokenRuleOrMissingUprightDoesNotQualify() {
        var page = sample();
        page.setRGB(120, 50, Color.WHITE.getRGB());
        assertThat(detect(page)).isNull();
        page = sample();
        page.setRGB(32, 43, Color.WHITE.getRGB());
        assertThat(detect(page)).isNull();
    }

    @Test
    void preservesColourAndArtworkJoiningTheUpperEdge() {
        var page = sample();
        page.setRGB(61, 42, Color.RED.getRGB());
        assertThat(detect(page)).isNull();
        page = sample();
        for (int y = 26; y < 46; y++) page.setRGB(82, y, Color.BLACK.getRGB());
        assertThat(detect(page)).isNull();
    }

    private static FramedHeading detect(BufferedImage page) {
        var polygon = CleanBoxPainterTest.rectangle(.2, .26, .8, .5);
        return FramedHeading.detect(page, new RasterPolygon(polygon, 200, 100));
    }

    private static BufferedImage sample() {
        var page = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
        var g = page.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 200, 100);
            g.setColor(Color.BLACK);
            g.fillRect(0, 50, 200, 3);
            g.fillRect(32, 32, 1, 18);
            g.drawLine(32, 32, 55, 20);
            for (int x = 44; x < 156; x += 12) g.fillRect(x, 33, 4, 17);
        } finally {
            g.dispose();
        }
        return page;
    }
}
