package com.toonlira.translationgateway.infrastructure.rendering;

import com.toonlira.translationgateway.infrastructure.rendering.RasterPolygon.Bounds;
import java.awt.image.BufferedImage;
import java.util.List;

/** Bold isolated kana on pale paper interspersed with thin lines of illustration. */
final class FreeLettering {
    // The observed white keylines extend up to five pixels from the black core.
    private static final int KEYLINE = 5;
    private static final int MARGIN = KEYLINE + 3;
    private static final byte INK = 1, SEEN = 2, GLYPH = 3;
    private final Bounds box;
    private final int width;
    private final byte[] pixels;
    private final boolean[] cleanup;
    private int paper = 255;
    private int horizon;

    private FreeLettering(Bounds box) {
        this.box = box;
        width = box.right() - box.left() + 2 * MARGIN;
        pixels = new byte[width * (box.bottom() - box.top() + 2 * MARGIN)];
        cleanup = new boolean[pixels.length];
    }

    static FreeLettering detect(BufferedImage page, CleanBoxPainter.CleanRegion region) {
        var text = region.region().sourceText().strip();
        if (text.length() < 3 || text.length() > 6 || !text.codePoints().allMatch(c ->
            Character.UnicodeScript.of(c) == Character.UnicodeScript.HIRAGANA)) return null;
        var b = region.polygon().bounds();
        int w = b.right() - b.left(), h = b.bottom() - b.top();
        if (w < 40 || h < 40 || w > 256 || h > 256 || b.left() < MARGIN || b.top() < MARGIN
            || b.right() + MARGIN > page.getWidth() || b.bottom() + MARGIN > page.getHeight()) return null;
        var mask = new FreeLettering(b);
        if (!mask.read(page) || !mask.separate(region.polygon(), StrayLetters.reach(region), text.length())) return null;
        mask.markCleanup();
        return mask;
    }

    private boolean read(BufferedImage image) {
        int light = 0;
        int[] tones = new int[256];
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            int rgb = image.getRGB(x(i), y(i)), gray = rgb & 255;
            if (rgb >>> 24 != 255 || gray != (rgb >> 8 & 255) || gray != (rgb >> 16 & 255)) return false;
            if (gray < 150) pixels[i] = INK;
            if (gray >= 225) {
                light++;
                tones[gray]++;
            }
        }
        // A second flat tone covering a substantial part of the crop is the backing of
        // white-outlined lettering. Below its last continuous band retain the white paper.
        for (int gray = 225; gray < 250; gray++) {
            if (tones[gray] * 5 < pixels.length) continue;
            paper = gray;
            for (int row = 0; row < pixels.length; row += width) {
                int count = 0;
                for (int i = row; i < row + width; i++)
                    if ((image.getRGB(x(i), y(i)) & 255) == paper) count++;
                if (count >= width / 10) horizon = y(row) - StrayLetters.FRINGE_PX;
            }
            break;
        }
        return light * 2 > pixels.length;
    }

    private boolean separate(RasterPolygon polygon, int span, int letters) {
        int[] queue = new int[pixels.length];
        int bodies = 0, left = box.right(), right = box.left(), top = box.bottom(), bottom = box.top();
        for (int start = 0; start < pixels.length; start++) {
            if (start % width == 0) CleanBoxPainter.checkInterrupted();
            if (pixels[start] != INK) continue;
            int count = 1, thick = 0, inside = 0;
            int minX = x(start), maxX = minX, minY = y(start), maxY = minY;
            queue[0] = start;
            pixels[start] = SEEN;
            boolean edge = false;
            for (int k = 0; k < count; k++) {
                int i = queue[k];
                minX = Math.min(minX, x(i));
                maxX = Math.max(maxX, x(i));
                maxY = Math.max(maxY, y(i));
                if (polygon.contains(x(i), y(i))) inside++;
                boolean solid = true;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int j = i + dy * width + dx;
                    if (j < 0 || j >= pixels.length || i % width + dx < 0 || i % width + dx >= width) {
                        edge = true;
                        solid = false;
                    } else if (pixels[j] == 0) solid = false;
                    else if (pixels[j] == INK) {
                        pixels[j] = SEEN;
                        queue[count++] = j;
                    }
                }
                if (solid) thick++;
            }
            // A three-pixel core along much of the stroke separates brush lettering from panel lines.
            if (inside == 0 || thick * 3 < count) continue;
            if (edge || maxX - minX >= span || maxY - minY >= span) return false;
            // Small detached accents can straddle the side of the OCR box.
            if (inside * 5 < 4 * count && (inside * 8 < count || maxX - minX > span / 5 || maxY - minY > span / 4))
                return false;
            if (maxY - minY >= span / 3) bodies++;
            left = Math.min(left, minX);
            right = Math.max(right, maxX);
            top = Math.min(top, minY);
            bottom = Math.max(bottom, maxY);
            for (int k = 0; k < count; k++) pixels[queue[k]] = GLYPH;
        }
        return bodies >= letters - 1 && bodies <= letters + 1
            && (right - left) * 4 >= 3 * (box.right() - box.left())
            && (bottom - top) * 4 >= 3 * (box.bottom() - box.top());
    }

    boolean outlined() { return paper != 255; }

    private boolean nearby(Bounds other) {
        return other != null && other.left() < box.right() + MARGIN && other.right() > box.left() - MARGIN
            && other.top() < box.bottom() + MARGIN && other.bottom() > box.top() - MARGIN;
    }

    boolean intersects(Bounds other, Bounds room) {
        if (!nearby(other)) return false;
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            if (contains(other, i) && (contains(room, i) || cleanup[i])) return true;
        }
        return false;
    }

    private boolean contains(Bounds bounds, int i) {
        return x(i) >= bounds.left() && x(i) < bounds.right() && y(i) >= bounds.top() && y(i) < bounds.bottom();
    }

    // Reserve the full erase fringe and the proposed lettering against actual neighbours, including
    // a rotated effect whose enclosing rectangle may overlap while its ink is outside the label.
    Bounds room(List<CleanBoxPainter.CleanRegion> regions, int index) {
        int inset = box.right() - box.left() > box.bottom() - box.top() ? (box.right() - box.left()) / 8 : -4;
        int left = box.left() + inset, right = box.right() - inset;
        int top = box.top(), bottom = box.bottom(), middle = (top + bottom) / 2;
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] == SEEN && x(i) >= left - 1 && x(i) <= right) {
                if (y(i) < middle) top = Math.max(top, y(i) + 2);
                else bottom = Math.min(bottom, y(i) - 1);
            }
        }
        if (bottom <= top) return null;
        var room = new Bounds(left, top, right, bottom);
        for (int n = 0; n < regions.size(); n++) {
            if (n == index) continue;
            var polygon = regions.get(n).polygon();
            if (!nearby(polygon.bounds())) continue;
            for (int i = 0; i < pixels.length; i++) {
                if (i % width == 0) CleanBoxPainter.checkInterrupted();
                if (polygon.contains(x(i), y(i)) && (contains(room, i) || cleanup[i])) return null;
            }
        }
        return room;
    }

    // Dilate from the actual brush strokes. Remove only the narrow fringe on white paper.
    // Thin linework and its antialiasing have priority over a nearby white keyline.
    private void markCleanup() {
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            if (pixels[i] != GLYPH) continue;
            int radius = outlined() ? KEYLINE : 1;
            for (int dy = -radius; dy <= radius; dy++) for (int dx = -radius; dx <= radius; dx++) {
                int j = i + dy * width + dx;
                if (j < 0 || j >= pixels.length || i % width + dx < 0 || i % width + dx >= width) continue;
                if (Math.max(Math.abs(dx), Math.abs(dy)) <= 1 || y(j) <= horizon && dx * dx + dy * dy <= radius * radius)
                    cleanup[j] = true;
            }
        }
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] != SEEN) continue;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int j = i + dy * width + dx;
                if (j >= 0 && j < pixels.length && i % width + dx >= 0 && i % width + dx < width) cleanup[j] = false;
            }
        }
    }

    void erase(BufferedImage page) {
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            int tone = y(i) <= horizon ? paper : 255;
            if (cleanup[i]) page.setRGB(x(i), y(i), 0xff000000 | tone * 0x10101);
        }
    }

    private int x(int i) { return box.left() - MARGIN + i % width; }
    private int y(int i) { return box.top() - MARGIN + i / width; }
}
