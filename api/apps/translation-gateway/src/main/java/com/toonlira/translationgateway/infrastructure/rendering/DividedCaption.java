package com.toonlira.translationgateway.infrastructure.rendering;

import com.toonlira.translationgateway.infrastructure.rendering.RasterPolygon.Bounds;
import java.awt.image.BufferedImage;

/** Two white rows sharing one OCR box. A vertical strip of paper separates the upper label from an icon. */
record DividedCaption(Bounds box, Bounds upper, Bounds lower, Rule rule, int[] wall) {
    // Leave the antialiased edge of the ruled frame intact, including on skewed scans.
    private static final int GUARD = 3;
    private static final int DARK = 160;

    static DividedCaption detect(BufferedImage image, RasterPolygon polygon) {
        var b = polygon.bounds();
        int w = b.right() - b.left(), h = b.bottom() - b.top();
        // Require space for two rows and an icon. Bound the search to small, axis-aligned labels.
        if (w < 60 || h < 48 || w > 320 || h > 320 || w < h / 2 || w > 3 * h
            || !polygon.contains(b.left(), b.top()) || !polygon.contains(b.right() - 1, b.top())
            || !polygon.contains(b.left(), b.bottom() - 1) || !polygon.contains(b.right() - 1, b.bottom() - 1)) return null;
        int[] wall = new int[h];
        int right = b.right(), thin = 0;
        for (int y = b.top(); y < b.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            int x = b.right() - 1;
            while (x > b.right() - w / 5 && !dark(image, x, y)) x--;
            if (x <= b.right() - w / 5 || y > b.top() && Math.abs(x - wall[y - b.top() - 1]) > 2) return null;
            if (!dark(image, x - GUARD, y)) thin++;
            wall[y - b.top()] = x;
            right = Math.min(right, x);
        }
        // Where glyphs touch the border, follow the outer edge and retain at least two pixels.
        // Thicker or solid boundaries do not give a reliable contour.
        if (thin * 2 < h) return null;
        var rule = Rule.find(image, b, right - GUARD);
        if (rule == null) return null;
        int topEnd = Math.min(rule.y(b.left()), rule.y(b.right())) - GUARD;
        int bottomStart = Math.max(rule.y(b.left()), rule.y(b.right())) + GUARD;
        int start = labelStart(image, b, rule);
        if (start < 0) return null;
        var upper = new Bounds(start, b.top(), right - 2 * GUARD, topEnd);
        var lower = new Bounds(b.left(), bottomStart, right - 2 * GUARD, b.bottom() - GUARD);
        // Leave the antialiasing on the inner edge. Only approach the two-pixel core
        // when a horizontal stroke actually runs into the wall.
        for (int i = 0; i < wall.length; i++) {
            int x = wall[i], y = b.top() + i;
            boolean joined = dark(image, x - 2, y) && dark(image, x - 3, y) && dark(image, x - 4, y);
            wall[i] = x - (joined ? 1 : GUARD);
        }
        return new DividedCaption(b, upper, lower, rule, wall);
    }

    // A blank channel must have ink on its left. Keep everything on that side, even disconnected detail.
    private static int labelStart(BufferedImage image, Bounds b, Rule rule) {
        int w = b.right() - b.left(), gap = 0, occupied = 0;
        for (int x = b.left(); x < b.left() + w / 2; x++) {
            boolean ink = false;
            for (int y = b.top(); y < rule.y(x) - GUARD; y++) {
                if (dark(image, x, y)) { ink = true; break; }
            }
            if (ink) {
                if (occupied >= w / 5 && gap >= GUARD + 1) return x - 1;
                occupied++;
                gap = 0;
            } else gap++;
        }
        return -1;
    }

    private static boolean dark(BufferedImage image, int x, int y) {
        return CleanBoxPainter.luminance(image.getRGB(x, y)) < DARK;
    }

    private boolean writable(int x, int y) {
        if (x >= wall[y - box.top()]) return false;
        int delta = y - rule.y(x);
        return delta > GUARD || delta < -GUARD && x >= upper.left();
    }

    boolean onPaper(BufferedImage image) {
        int topInk = 0, bottomInk = 0, white = 0, samples = 0;
        for (int y = box.top(); y < box.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            for (int x = box.left(); x < box.right(); x++) {
                if (!writable(x, y)) continue;
                int rgb = image.getRGB(x, y);
                int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if (rgb >>> 24 != 255 || r != g || g != b) return false;
                samples++;
                if (r == 255) white++;
                if (r < DARK) {
                    if (y < rule.y(x)) topInk++;
                    else bottomInk++;
                }
            }
        }
        int width = box.right() - box.left();
        return white * 3 >= samples * 2 && topInk >= width && bottomInk >= width;
    }

    // Include the pale fringe next to a stroke without whitening the grey shading between labels.
    void erase(BufferedImage image) {
        int w = box.right() - box.left();
        boolean[] mask = new boolean[w * (box.bottom() - box.top())];
        for (int y = box.top(); y < box.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            for (int x = box.left(); x < box.right(); x++) {
                if (!writable(x, y) || !dark(image, x, y)) continue;
                for (int row = Math.max(box.top(), y - 1); row <= Math.min(box.bottom() - 1, y + 1); row++) {
                    for (int col = Math.max(box.left(), x - 1); col <= Math.min(box.right() - 1, x + 1); col++) {
                        if (writable(col, row)) mask[(row - box.top()) * w + col - box.left()] = true;
                    }
                }
            }
        }
        for (int y = box.top(); y < box.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            for (int x = box.left(); x < box.right(); x++) {
                if (mask[(y - box.top()) * w + x - box.left()])
                    image.setRGB(x, y, 0xffffffff);
            }
        }
    }

    record Rule(int left, int height, double slope) {
        int y(int x) { return height + (int) Math.round((x - left) * slope); }

        static Rule find(BufferedImage image, Bounds b, int end) {
            int h = b.bottom() - b.top(), span = end - b.left();
            // Fit the centres of thin strokes on opposite sides, then require uninterrupted ink.
            for (int y = b.top() + h / 3; y < b.bottom() - h / 4; y++) {
                CleanBoxPainter.checkInterrupted();
                if (!centre(image, b.left(), y)) continue;
                int drift = Math.min(span / 5, h / 5);
                for (int z = y - drift; z <= y + drift; z++) {
                    if (!centre(image, end, z)) continue;
                    var rule = new Rule(b.left(), y, (double) (z - y) / span);
                    int x = b.left();
                    while (x < end && dark(image, x, rule.y(x))) x++;
                    if (x == end) return rule;
                }
            }
            return null;
        }

        private static boolean centre(BufferedImage image, int x, int y) {
            return dark(image, x, y) && !dark(image, x, y - 2) && !dark(image, x, y + 2);
        }
    }
}
