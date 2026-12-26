package com.toonlira.translationgateway.infrastructure.rendering;

import static com.toonlira.translationgateway.infrastructure.rendering.CleanBoxPainter.luminance;

import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.BitSet;
import java.util.function.IntBinaryOperator;

/** A hollow, slanted initial beside an erased row of capitals on light paper. */
final class OutlinedInitial {
    private static final int DARK = 130;

    private OutlinedInitial() { }

    static boolean erase(BufferedImage image, RasterPolygon polygon, String source, IntBinaryOperator before) {
        var box = polygon.bounds();
        int h = box.bottom() - box.top(), x = box.left(), y = box.top();
        if (h < 16 || h > 64 || box.right() - x < 6 * h || x < 2 || y < 3
                || box.bottom() + 3 > image.getHeight()) return false;
        String line = source.strip();
        if (line.isEmpty() || !Character.isUpperCase(line.codePointAt(0)) || line.lines().count() != 1
                || line.codePoints().anyMatch(Character::isLowerCase)
                || line.codePoints().filter(Character::isUpperCase).count() < 8) return false;

        // The first full-height stroke must be isolated even in the original, before its neighbours were erased.
        int side = h + 6;
        boolean[] seen = new boolean[side * side];
        for (int j = 3; j < side - 3; j++) for (int i = 3; i < side - 3; i++) {
            if (seen[j * side + i] || luminance(image.getRGB(x + i - 3, y + j - 3)) >= DARK) continue;
            var queue = new ArrayDeque<Integer>();
            queue.add(j * side + i);
            seen[j * side + i] = true;
            var core = new BitSet();
            int[] left = new int[side], right = new int[side];
            Arrays.fill(left, side);
            int top = j, bottom = j, count = 0, inside = 0;
            boolean isolated = true;
            while (!queue.isEmpty()) {
                int index = queue.remove(), u = index % side, v = index / side;
                int px = x + u - 3, py = y + v - 3;
                if (u == 0 || v == 0 || u == side - 1 || v == side - 1) { isolated = false; continue; }
                if (image.getRGB(px, py) != before.applyAsInt(px, py)) isolated = false;
                if (polygon.contains(px, py)) inside++;
                core.set(index);
                count++;
                top = Math.min(top, v);
                bottom = Math.max(bottom, v);
                left[v] = Math.min(left[v], u);
                right[v] = Math.max(right[v], u);
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int n = index + dy * side + dx;
                    if (!seen[n] && luminance(before.applyAsInt(px + dx, py + dy)) < DARK) {
                        seen[n] = true;
                        queue.add(n);
                    }
                }
            }
            int height = bottom - top + 1;
            if (!isolated || top < 2 || bottom >= side - 2 || height < h * .75 || height > h
                    || inside < count * StrayLetters.MIN_INSIDE) continue;
            int l = Arrays.stream(left).min().orElseThrow(), r = Arrays.stream(right).max().orElseThrow();
            if (r >= side - 2 || l < 3 || l > 3 + h / 4 || r - l + 1 < height / 2 || r - l + 1 > height
                    || left[top + height / 4] - left[bottom - height / 4] < height / 6) continue;
            int hollow = 0;
            for (int row = top; row <= bottom; row++) {
                int mid = (left[row] + right[row]) / 2;
                if (right[row] - left[row] >= height / 3 && luminance(before.applyAsInt(x + mid - 3, y + row - 3)) > 180)
                    hollow++;
            }
            if (hollow * 2 < height) continue;
            var interior = enclosed(core, side);
            if (interior.cardinality() < height * height / 10) continue;
            for (int n = interior.nextSetBit(0); n >= 0; n = interior.nextSetBit(n + 1))
                if (luminance(before.applyAsInt(x + n % side - 3, y + n / side - 3)) < DARK) return false;
            int end = x + r - 3;
            if (!erasedRow(image, before, end, y, h)) continue;
            // Extend the cleaned paper by scanline. Never borrow from a dark or illustrated row.
            for (int row = top; row <= bottom; row++)
                if (luminance(image.getRGB(end + 4, y + row - 3)) < 180) return false;
            for (int row = top - 1; row <= bottom + 1; row++) {
                int py = y + row - 3;
                int paper = image.getRGB(end + 4, y + Math.clamp(row, top, bottom) - 3);
                for (int u = l - 1; u <= r + 1; u++) {
                    int px = x + u - 3;
                    boolean near = interior.get(row * side + u), foreign = false;
                    for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                        if (core.get((row + dy) * side + u + dx)) near = true;
                        else if (luminance(before.applyAsInt(px + dx, py + dy)) < DARK) foreign = true;
                    }
                    if (near && !foreign) image.setRGB(px, py, paper);
                }
            }
            return true;
        }
        return false;
    }

    /** Four-connected paper that cannot reach the exterior through the eight-connected outline. */
    private static BitSet enclosed(BitSet core, int side) {
        var remaining = new BitSet(side * side);
        remaining.set(0, side * side);
        remaining.andNot(core);
        var queue = new ArrayDeque<Integer>();
        queue.add(0);
        remaining.clear(0);
        int[] steps = {-side, -1, 1, side};
        while (!queue.isEmpty()) {
            int at = queue.remove();
            for (int step : steps) {
                int next = at + step;
                if (next < 0 || !remaining.get(next)) continue;
                if (Math.abs(step) == 1 && next / side != at / side) continue;
                remaining.clear(next);
                queue.add(next);
            }
        }
        return remaining;
    }

    private static boolean erasedRow(BufferedImage image, IntBinaryOperator before, int end, int y, int h) {
        for (int block = 0; block < 2; block++) {
            int erased = 0;
            for (int x = end + 1 + block * h; x <= end + (block + 1) * h; x++)
                for (int j = y + h / 4; j < y + 3 * h / 4; j++)
                    if (luminance(before.applyAsInt(x, j)) < DARK && luminance(image.getRGB(x, j)) > 180) erased++;
            if (erased < h * h / 16) return false;
        }
        return true;
    }
}
