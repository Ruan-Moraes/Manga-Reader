package com.toonlira.translationgateway.infrastructure.rendering;

import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.function.IntBinaryOperator;

/** Recover an opening mark joined to a balloon border only through antialiasing. */
final class PairedPunctuation {
    private static final int BAND = 32;

    private PairedPunctuation() { }

    static boolean erase(BufferedImage image, RasterPolygon polygon, String source, int paper, IntBinaryOperator before) {
        var box = polygon.bounds();
        if (box.right() - box.left() < 3 * BAND || CleanBoxPainter.distance(paper, 0xffffffff) > 30
                || source.lines().map(String::strip).noneMatch(PairedPunctuation::quoted)) return false;
        int left = box.left(), top = box.top(), height = box.bottom() - top;
        var seen = new BitSet(BAND * height);
        for (int y = 0; y < height; y++) {
            CleanBoxPainter.checkInterrupted();
            for (int x = 0; x < BAND; x++) {
                int index = y * BAND + x;
                if (seen.get(index) || !dark(image.getRGB(left + x, top + y))) continue;
                var queue = new ArrayDeque<Integer>();
                queue.add(index);
                seen.set(index);
                int l = x, r = x, t = y, b = y, count = 0;
                boolean isolated = true;
                while (!queue.isEmpty()) {
                    int i = queue.remove(), u = i % BAND, v = i / BAND;
                    count++;
                    l = Math.min(l, u); r = Math.max(r, u);
                    t = Math.min(t, v); b = Math.max(b, v);
                    if (!polygon.contains(left + u, top + v)
                            || image.getRGB(left + u, top + v) != before.applyAsInt(left + u, top + v)) isolated = false;
                    for (int j = v - 1; j <= v + 1; j++) for (int k = u - 1; k <= u + 1; k++) {
                        if (j < 0 || j >= height || k < 0 || k >= BAND) { isolated = false; continue; }
                        if (!dark(before.applyAsInt(left + k, top + j))) continue;
                        int n = j * BAND + k;
                        if (!seen.get(n)) { seen.set(n); queue.add(n); }
                    }
                }
                int w = r - l + 1, h = b - t + 1;
                if (!isolated || count < StrayLetters.MIN_PIXELS || h < 5 || h > 20 || w < h || w > 2 * h) continue;
                if (match(image, polygon, before, left + l, top + t, w, h, count, paper)) return true;
            }
        }
        return false;
    }

    private static boolean quoted(String line) {
        return !line.isEmpty() && Character.getType(line.codePointAt(0)) == Character.INITIAL_QUOTE_PUNCTUATION
            && line.codePoints().anyMatch(c -> Character.getType(c) == Character.FINAL_QUOTE_PUNCTUATION);
    }

    private static boolean dark(int rgb) {
        return (rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255) < 384;
    }

    private static boolean match(BufferedImage image, RasterPolygon polygon, IntBinaryOperator before,
                                 int left, int top, int w, int h, int count, int paper) {
        // Reject other dark components inside the core box. The frame may pass near a corner.
        int core = 0;
        for (int y = top; y < top + h; y++) for (int x = left; x < left + w; x++) {
            if (!polygon.contains(x, y)) return false;
            if (dark(before.applyAsInt(x, y))) core++;
        }
        if (core != count) return false;
        int right = polygon.bounds().right();
        for (int end = right; end >= right - BAND + w; end--) {
            int other = 0, overlap = 0;
            for (int y = top; y < top + h; y++) for (int dx = 0; dx < w; dx++) {
                int x = end - 1 - dx;
                if (!dark(before.applyAsInt(x, y))) continue;
                if (!polygon.contains(x, y) || CleanBoxPainter.distance(image.getRGB(x, y), paper)
                        > CleanBoxPainter.BACKGROUND_DISTANCE) continue;
                other++;
                if (dark(image.getRGB(left + dx, y))) overlap++;
            }
            // Dice similarity of at least 90% to ink already removed on the opposite side.
            if (20 * overlap < 9 * (count + other)) continue;
            for (int y = top; y < top + h; y++) for (int x = left; x < left + w; x++)
                if (CleanBoxPainter.distance(image.getRGB(x, y), paper) > CleanBoxPainter.BACKGROUND_DISTANCE
                        && belongsToMark(before, x, y, left, top, w, h))
                    image.setRGB(x, y, paper);
            return true;
        }
        return false;
    }

    // Preserve the antialiasing of a neighbouring contour, even at a corner of the mark's box.
    private static boolean belongsToMark(IntBinaryOperator before, int x, int y, int left, int top, int w, int h) {
        boolean near = false;
        for (int v = y - 1; v <= y + 1; v++) for (int u = x - 1; u <= x + 1; u++) {
            if (!dark(before.applyAsInt(u, v))) continue;
            if (u < left || u >= left + w || v < top || v >= top + h) return false;
            near = true;
        }
        return near;
    }
}
