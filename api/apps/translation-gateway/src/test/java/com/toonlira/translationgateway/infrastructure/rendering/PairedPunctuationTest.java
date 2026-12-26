package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PairedPunctuationTest {
    @ParameterizedTest
    @ValueSource(strings = {"pair", "unquoted", "touching", "unremoved", "different", "tinted"})
    void requiresAnIsolatedSourceMarkAndAnErasedMirror(String variant) {
        int paper = 0xffffffff, black = 0xff000000;
        var image = CleanBoxPainterTest.fixture(200, 100, paper);
        var box = new RasterPolygon(CleanBoxPainterTest.rectangle(.1, .1, .9, .9), 200, 100);
        for (int y = 0; y < 9; y++) for (int i = 0; i < 5; i++) {
            int dx = Math.abs(y - 4) + i;
            image.setRGB(25 + dx, 40 + y, black);
            image.setRGB(170 - dx, 40 + y, black);
        }
        if (variant.equals("touching")) for (int x = 10; x < 26; x++) image.setRGB(x, 44, black);
        if (variant.equals("different")) for (int x = 161; x <= 170; x++)
            for (int y = 40; y < 49; y++) image.setRGB(x, y, black);
        // A border just outside the mark's upper corner, with a grey edge inside its bounding box.
        image.setRGB(24, 40, black);
        image.setRGB(25, 40, 0xffaaaaaa);
        var before = RegionChecks.copy(image);
        if (!variant.equals("unremoved")) for (int x = 161; x <= 170; x++)
            for (int y = 40; y < 49; y++) image.setRGB(x, y, paper);
        var original = RegionChecks.copy(image);
        boolean erased = PairedPunctuation.erase(image, box, variant.equals("unquoted") ? "Some text" : "“Some text”",
            variant.equals("tinted") ? 0xffdddddd : paper, before::getRGB);
        assertThat(erased).isEqualTo(variant.equals("pair"));
        assertThat(image.getRGB(24, 40)).isEqualTo(black);
        assertThat(image.getRGB(25, 40)).isEqualTo(0xffaaaaaa);
        if (erased) assertThat(image.getRGB(25, 44)).isEqualTo(paper);
        else assertThat(RegionChecks.identical(original, image, new java.awt.Rectangle(0, 0, 200, 100))).isTrue();
    }
}
