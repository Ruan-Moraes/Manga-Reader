package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Rectangle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StackedRepeatTest {
    @ParameterizedTest
    @ValueSource(strings = {"repeat", "other-word", "different", "touching", "reserved", "colour", "both-present"})
    void removesOnlyAConfirmedRepeatOnPaper(String variant) {
        int black = 0xff000000, white = 0xffffffff;
        var image = CleanBoxPainterTest.fixture(120, 120, white);
        var polygon = new RasterPolygon(CleanBoxPainterTest.rectangle(.25, .25, .75, .75), 120, 120);
        for (int y = 0; y < 120; y++) image.setRGB(28, y, black);
        image.setRGB(29, 44, 0xff909090);
        for (int y = 0; y < 22; y++) for (int x = 0; x < 42; x++) {
            boolean stroke = y == 11 || x % 9 < 3;
            if (stroke) image.setRGB(30 + x, 33 + y, black);
            if (variant.equals("different") ? x == 12 || y % 6 == 0 : stroke)
                image.setRGB(37 + x, 68 + y, black);
        }
        if (variant.equals("touching")) image.setRGB(29, 44, black);
        if (variant.equals("colour")) image.setRGB(30, 44, 0xff000055);
        var before = RegionChecks.copy(image);
        if (!variant.equals("both-present")) for (int y = 68; y < 90; y++)
            for (int x = 37; x < 79; x++) image.setRGB(x, y, white);
        var cleaned = RegionChecks.copy(image);
        boolean erased = StackedRepeat.erase(image, polygon, variant.equals("other-word") ? "abcd" : "abab",
            before::getRGB, area -> variant.equals("reserved") && area.left() <= 30);
        assertThat(erased).isEqualTo(variant.equals("repeat"));
        if (!erased) assertThat(RegionChecks.identical(cleaned, image, new Rectangle(0, 0, 120, 120))).isTrue();
        else {
            assertThat(image.getRGB(30, 44)).isEqualTo(white);
            assertThat(image.getRGB(29, 44)).isEqualTo(0xff909090);
            assertThat(image.getRGB(28, 44)).isEqualTo(black);
        }
    }
}
