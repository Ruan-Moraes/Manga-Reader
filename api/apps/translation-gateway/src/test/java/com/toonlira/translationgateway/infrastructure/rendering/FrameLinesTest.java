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

    @Test
    void followsBendingCornerButRejectsInterruptionsInsideAndOutsideTheBox() {
        for (int gap : new int[]{-1, 45, 25}) {
            var image = new BufferedImage(160, 160, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < 160; x++) for (int y = 0; y < 160; y++) {
                int top = 72 - (3 * x + 2 * Math.max(0, x - 40)) / 6;
                boolean stroke = x >= 20 && x < 80 && x != gap && y >= top && y < top + 3;
                image.setRGB(x, y, stroke ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
            }
            var frames = FrameLines.capture(image, new int[]{31, 31, 140, 140});
            image.setRGB(40, 53, Color.WHITE.getRGB());
            frames.restore(image);
            assertThat(image.getRGB(40, 53)).isEqualTo((gap < 0 ? Color.BLACK : Color.WHITE).getRGB());
        }
    }

    @Test
    void shortBoxRequiresFullRuleBeyondItsMarginsAndRestoresOnlyTheOriginalStrip() {
        var image = new BufferedImage(160, 160, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 160; y++) for (int x = 0; x < 160; x++) {
            boolean full = x >= 40 && x < 120 && y >= 32 && y < 35;
            boolean shortRun = x >= 40 && x < 119 && y >= 124 && y < 127;
            image.setRGB(x, y, full || shortRun ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
        }
        var frames = FrameLines.capture(image, new int[]{60, 30, 100, 130});
        for (int x : new int[]{45, 80}) for (int y : new int[]{33, 125})
            image.setRGB(x, y, Color.WHITE.getRGB());
        frames.restore(image);
        assertThat(image.getRGB(80, 33)).isEqualTo(Color.BLACK.getRGB());
        assertThat(image.getRGB(80, 125)).isEqualTo(Color.WHITE.getRGB());
        assertThat(image.getRGB(45, 33)).isEqualTo(Color.WHITE.getRGB());
    }

    @Test
    void shallowArcNeedsBothOutsideContactsAndRejectsGapsAndBranches() {
        for (String variant : new String[]{"arc", "gap", "branch", "one-end"}) {
            var image = new BufferedImage(180, 160, BufferedImage.TYPE_INT_RGB);
            var g = image.createGraphics();
            try {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, 180, 160);
                g.setColor(Color.BLACK);
                for (int x = 40; x <= 140; x++) {
                    if (variant.equals("gap") && x == 100) continue;
                    int y = 39 - Math.abs(x - 90) / 4;
                    if (variant.equals("one-end") && x > 90) y = Math.max(y, 33);
                    g.fillRect(x, y, 1, 3);
                }
                g.fillRect(88, 48, 5, 20);
                if (variant.equals("branch")) g.fillRect(90, 40, 2, 12);
                var frames = FrameLines.capture(image, new int[]{20, 30, 160, 130});
                g.setColor(Color.WHITE);
                g.fillRect(20, 30, 140, 100);
                frames.restore(image);
                assertThat(image.getRGB(90, 40)).as(variant)
                    .isEqualTo((variant.equals("arc") ? Color.BLACK : Color.WHITE).getRGB());
                assertThat(image.getRGB(90, 48)).isEqualTo(Color.WHITE.getRGB());
            } finally {
                g.dispose();
            }
        }
    }
}
