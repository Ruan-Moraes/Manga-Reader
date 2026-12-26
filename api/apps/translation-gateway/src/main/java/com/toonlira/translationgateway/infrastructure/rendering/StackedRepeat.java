package com.toonlira.translationgateway.infrastructure.rendering;

import java.awt.image.BufferedImage;
import java.util.BitSet;
import java.util.function.IntBinaryOperator;
import java.util.function.Predicate;

/** Two handwritten copies of one word stacked on white paper, only the lower one cleaned. */
final class StackedRepeat {
    private static final int MARGIN = 3;

    private StackedRepeat() { }

    static boolean erase(BufferedImage page, RasterPolygon polygon, String source, IntBinaryOperator before,
                         Predicate<RasterPolygon.Bounds> reserved) {
        String text = source.strip();
        int half = text.length() / 2;
        if (half < 2 || half > 6 || !text.substring(0, half).equals(text.substring(half))
                || !text.codePoints().allMatch(Character::isLetter)) return false;
        var box = polygon.bounds();
        int x0 = box.left() - MARGIN, y0 = box.top() - MARGIN;
        int w = box.right() - x0 + MARGIN, h = box.bottom() - y0 + MARGIN;
        if (x0 < 0 || y0 < 0 || x0 + w > page.getWidth() || y0 + h > page.getHeight()
                || w < 24 || h < 32 || w > 192 || h > 192) return false;
        var ink = new BitSet(w * h);
        int white = 0;
        for (int i = 0; i < w * h; i++) {
            int rgb = before.applyAsInt(x0 + i % w, y0 + i / w);
            int gray = rgb & 255;
            if (rgb >>> 24 != 255 || gray != (rgb >> 8 & 255) || gray != (rgb >> 16 & 255)) return false;
            if (gray < 128) ink.set(i);
            if (gray == 255) white++;
        }
        if (white * 2 < w * h) return false;

        var pending = (BitSet) ink.clone();
        int[] queue = new int[w * h];
        BitSet upper = null, lower = null;
        for (int seed = pending.nextSetBit(0); seed >= 0; seed = pending.nextSetBit(seed + 1)) {
            int count = 1, left = w, right = 0, top = h, bottom = 0;
            queue[0] = seed;
            pending.clear(seed);
            boolean contained = true;
            for (int j = 0; j < count; j++) {
                int i = queue[j], x = i % w, y = i / w;
                left = Math.min(left, x); right = Math.max(right, x);
                top = Math.min(top, y); bottom = Math.max(bottom, y);
                // Only the already erased reference may spill one pixel below a rounded OCR edge.
                if (!polygon.contains(x0 + x, y0 + y)
                        && !(y0 + y == box.bottom() && polygon.contains(x0 + x, y0 + y - 1))) contained = false;
                for (int v = Math.max(0, y - 1); v <= Math.min(h - 1, y + 1); v++)
                    for (int u = Math.max(0, x - 1); u <= Math.min(w - 1, x + 1); u++) {
                        int next = v * w + u;
                        if (pending.get(next)) { pending.clear(next); queue[count++] = next; }
                    }
            }
            if (!contained || right - left + 1 < w / 2 || bottom - top + 1 < h / 4) continue;
            boolean first = bottom < h / 2;
            if ((!first && top <= h / 2) || (first ? upper : lower) != null) return false;
            var shape = new BitSet(w * h);
            for (int j = 0; j < count; j++) {
                int i = queue[j], x = x0 + i % w, y = y0 + i / w;
                int expected = first ? before.applyAsInt(x, y) : 0xffffffff;
                if (page.getRGB(x, y) != expected) return false;
                shape.set(i);
            }
            for (int row = top; row <= bottom; row++) {
                int start = shape.nextSetBit(row * w) % w, end = shape.previousSetBit((row + 1) * w - 1) % w;
                if (reserved.test(new RasterPolygon.Bounds(x0 + start - 1, y0 + row - 1,
                        x0 + end + 2, y0 + row + 2))) return false;
            }
            if (first) upper = shape;
            else lower = shape;
        }
        if (upper == null || lower == null || !matches(upper, lower, w)) return false;
        var clear = new BitSet(w * h);
        for (int i = upper.nextSetBit(0); i >= 0; i = upper.nextSetBit(i + 1)) {
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int n = i + dy * w + dx;
                if (!nearArt(n, w, ink, upper)) clear.set(n);
            }
        }
        for (int i = clear.nextSetBit(0); i >= 0; i = clear.nextSetBit(i + 1))
            page.setRGB(x0 + i % w, y0 + i / w, 0xffffffff);
        return true;
    }

    private static boolean nearArt(int index, int w, BitSet ink, BitSet upper) {
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
            int n = index + dy * w + dx;
            if (ink.get(n) && !upper.get(n)) return true;
        }
        return false;
    }

    // Register the tops and left edges independently, allowing one pixel of handwriting variation.
    private static boolean matches(BitSet upper, BitSet lower, int w) {
        int dx = left(lower, w) - left(upper, w);
        int dy = lower.nextSetBit(0) / w - upper.nextSetBit(0) / w;
        int total = upper.cardinality() + lower.cardinality();
        for (int y = dy - 1; y <= dy + 1; y++) for (int x = dx - 1; x <= dx + 1; x++) {
            int overlap = 0;
            for (int i = upper.nextSetBit(0); i >= 0; i = upper.nextSetBit(i + 1))
                if (i % w + x >= 0 && i % w + x < w && lower.get(i + y * w + x)) overlap++;
            if (5 * overlap >= 2 * total) return true; // Dice >= 0.8
        }
        return false;
    }

    private static int left(BitSet shape, int w) {
        int min = w;
        for (int i = shape.nextSetBit(0); i >= 0; i = shape.nextSetBit(i + 1)) min = Math.min(min, i % w);
        return min;
    }
}
