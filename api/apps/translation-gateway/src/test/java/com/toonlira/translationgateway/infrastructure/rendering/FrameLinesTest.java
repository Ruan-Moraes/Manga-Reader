package com.toonlira.translationgateway.infrastructure.rendering;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class FrameLinesTest {
    @Test
    void restoresCrossingRulesButNotLettersInteriorLinesOrSolidBackground() {
        var image = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 200, 200);
            g.setColor(Color.BLACK);
            g.fillRect(0, 32, 200, 3);
            g.fillRect(165, 0, 2, 200);
            g.fillRect(30, 41, 140, 2);
            g.fillRect(0, 90, 200, 2);
            g.fillRect(0, 155, 200, 25);
            var frames = FrameLines.capture(image, new int[]{30, 30, 170, 170});
            g.setColor(Color.WHITE);
            g.fillRect(30, 30, 140, 140);
            frames.restore(image);
            assertThat(image.getRGB(100, 33)).isEqualTo(Color.BLACK.getRGB());
            assertThat(image.getRGB(166, 100)).isEqualTo(Color.BLACK.getRGB());
            for (int y : new int[]{41, 90, 160}) assertThat(image.getRGB(100, y)).isEqualTo(Color.WHITE.getRGB());
        } finally {
            g.dispose();
        }
    }
}
