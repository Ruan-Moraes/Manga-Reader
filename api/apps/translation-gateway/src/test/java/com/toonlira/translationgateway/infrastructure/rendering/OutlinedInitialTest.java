package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Rectangle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OutlinedInitialTest {
    @ParameterizedTest
    @ValueSource(strings = {"outline", "solid", "border", "upright", "no-row", "mixed", "dark", "open", "inner-art"})
    void requiresIsolatedSlantedOutlineAndCleanedCapitals(String variant) {
        int ink = 0xff241900, paper = 0xffefdf92;
        var image = CleanBoxPainterTest.fixture(300, 100, paper);
        var polygon = new RasterPolygon(CleanBoxPainterTest.rectangle(.1, .3, .9, .54), 300, 100);
        for (int y = 0; y < 21; y++) {
            int left = 32 + (variant.equals("upright") ? 0 : (20 - y) / 3);
            for (int x = 0; x < 12; x++)
                if (x < 2 || x >= 10 || y < 2 || y >= 19 || variant.equals("solid"))
                    image.setRGB(left + x, 31 + y, ink);
        }
        image.setRGB(40, 42, 0xffe8e1b2);
        if (variant.equals("open")) for (int y = 31; y < 33; y++) image.setRGB(42, y, paper);
        if (variant.equals("inner-art")) image.setRGB(40, 42, ink);
        for (int y = 0; y < 100; y++) image.setRGB(29, y, ink);
        if (variant.equals("border")) for (int x = 29; x <= 32; x++) image.setRGB(x, 51, ink);
        if (!variant.equals("no-row")) for (int x = 52; x < 102; x += 3)
            for (int y = 36; y < 48; y++) image.setRGB(x, y, ink);
        var before = RegionChecks.copy(image);
        for (int x = 52; x < 102; x++) for (int y = 36; y < 48; y++) image.setRGB(x, y, paper);
        if (variant.equals("dark")) image.setRGB(53, 40, ink);
        var cleaned = RegionChecks.copy(image);
        boolean erased = OutlinedInitial.erase(image, polygon, variant.equals("mixed") ? "Some words" : "SOME WORDS", before::getRGB);
        assertThat(erased).isEqualTo(variant.equals("outline"));
        if (!erased) assertThat(RegionChecks.identical(cleaned, image, new Rectangle(0, 0, 300, 100))).isTrue();
        else {
            assertThat(image.getRGB(40, 42)).isEqualTo(paper);
            assertThat(image.getRGB(32, 51)).isEqualTo(paper);
            assertThat(image.getRGB(29, 51)).isEqualTo(ink);
        }
    }
}
