package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class OutlinedRowsTest {
    private static final BundledRenderingFonts FONTS = new BundledRenderingFonts();

    @Test
    void aSubtitleCanRepeatTheNameWithoutErasingTheColourLogo() throws Exception {
        var image = cover();
        var before = RegionChecks.copy(image);
        var request = RegionChecks.request(image, "ja", List.of(
            new RegionChecks.Text("ほしぞら!", "Estrelas!", CleanBoxPainterTest.rectangle(64 / 1246., 69 / 1635., 827 / 1246., 310 / 1635.)),
            new RegionChecks.Text("第3話「ほしぞらを見よう」", "Episódio 3: \"Estrelas no céu!\"",
                CleanBoxPainterTest.rectangle(54 / 1246., 280 / 1635., 435 / 1246., 373 / 1635.))))
            .withLetteringHints(Set.of(new UUID(0, 2)));
        var painter = new PageRasterPainter(FONTS, (page, box, quad) -> {
            throw new AssertionError("The subtitle rectangle overlaps the drawn title");
        });
        var result = painter.paint(image, request);
        assertColourIntact(before, image, new Rectangle(54, 280, 381, 93));
        assertThat(result.getFirst().kept()).isTrue();
        assertThat(result.getLast().overflow()).isFalse();
        assertThat(RegionChecks.identical(before, image, new Rectangle(345, 245, 205, 78))).isTrue();
        assertThat(RegionChecks.changedOutside(before, image, List.of(
            new Rectangle(54, 280, 381, 93)))).isZero();
    }

    @Test
    void preservesTheUntranslatedAddressAndArtworkAroundCredits() throws Exception {
        var image = cover();
        var before = RegionChecks.copy(image);
        var request = RegionChecks.request(image, "ja", List.of(new RegionChecks.Text(
            "出版社「雑誌の表紙」アート制作スタッフ発行https://example.org/magazine",
            "Editora das Artes Publicado pela Casa da Ilustração https://example.org/magazine",
            CleanBoxPainterTest.rectangle(693 / 1246., 1483 / 1635., 1133 / 1246., 1584 / 1635.))));
        var result = new PageRasterPainter(FONTS).paint(image, request);
        assertColourIntact(before, image, new Rectangle(693, 1483, 440, 101));
        assertThat(result.getFirst().overflow()).isFalse();
        assertThat(RegionChecks.changedOutside(before, image, List.of(
            new Rectangle(693, 1483, 440, 68)))).isZero();
        assertThat(RegionChecks.identical(before, image, new Rectangle(1060, 1520, 77, 80))).isTrue();
    }

    @Test
    void aPartialNameInsideAnotherWordDoesNotJustifyKeepingALogo() throws Exception {
        var image = cover();
        var request = RegionChecks.request(image, "ja", List.of(
            new RegionChecks.Text("ほし", "Estrela", CleanBoxPainterTest.rectangle(64 / 1246., 69 / 1635., 827 / 1246., 310 / 1635.)),
            new RegionChecks.Text("夜空", "Estrelas no céu",
                CleanBoxPainterTest.rectangle(54 / 1246., 280 / 1635., 435 / 1246., 373 / 1635.))));
        var regions = new CleanBoxPainter().prepare(image, request);
        assertThat(OutlinedRows.logo(image, regions.getFirst(), regions.getLast())).isFalse();
    }

    @Test
    void rejectsAnEditedOrOmittedAddress() {
        assertThat(OutlinedRows.credits("案内 https://example.org/a", "Guia https://example.org/b")).isNull();
        assertThat(OutlinedRows.credits("案内 https://example.org/a", "Guia")).isNull();
    }

    @Test
    void anOverlongSubtitleLeavesBothOriginalsIntact() throws Exception {
        var image = cover();
        var before = RegionChecks.copy(image);
        var request = RegionChecks.request(image, "ja", List.of(
            new RegionChecks.Text("ほしぞら!", "Estrelas!", CleanBoxPainterTest.rectangle(64 / 1246., 69 / 1635., 827 / 1246., 310 / 1635.)),
            new RegionChecks.Text("第3話「ほしぞらを見よう」", "Estrelas " + "no céu ".repeat(7),
                CleanBoxPainterTest.rectangle(54 / 1246., 280 / 1635., 435 / 1246., 373 / 1635.))))
            .withLetteringHints(Set.of(new UUID(0, 2)));
        var result = new PageRasterPainter(FONTS, (page, box, quad) -> {
            throw new AssertionError("Unsafe inpaint");
        }).paint(image, request);
        assertThat(result.getFirst().kept()).isFalse();
        assertThat(result.getLast().overflow()).isTrue();
        assertThat(RegionChecks.identical(before, image, new Rectangle(0, 0, image.getWidth(), image.getHeight()))).isTrue();
    }

    private static void assertColourIntact(BufferedImage before, BufferedImage after, Rectangle area) {
        int changed = 0;
        for (int y = area.y; y < area.y + area.height; y++) {
            for (int x = area.x; x < area.x + area.width; x++) {
                var colour = new Color(before.getRGB(x, y));
                int high = Math.max(colour.getRed(), Math.max(colour.getGreen(), colour.getBlue()));
                int low = Math.min(colour.getRed(), Math.min(colour.getGreen(), colour.getBlue()));
                if (high - low > 35 && before.getRGB(x, y) != after.getRGB(x, y)) changed++;
            }
        }
        assertThat(changed).isZero();
    }

    private static BufferedImage cover() throws Exception {
        return RegionChecks.copy(ImageIO.read(Path.of("../../../web/apps/gateway-tester/corpus/ubunchu-ja-ch01/p01.png").toFile()));
    }
}
