package com.toonlira.translationgateway.infrastructure.rendering;

import com.toonlira.translationgateway.infrastructure.rendering.RasterPolygon.Bounds;
import java.awt.image.BufferedImage;

/** A single row on white paper above drawing strokes entering the lower part of the OCR box. */
final class OverlappingLettering {
    // The write margin must stay within the area reserved by PageRasterPainter.isolated.
    private static final int MARGIN = IsolatedLettering.MARGIN;
    private static final int MAX_AREA = 256 * 256;
    private static final byte PAPER = 0, CORE = 1, VISITED = 2, LETTER = 3, ART = 4;
    private final Bounds box;
    private final int width;
    private final byte[] pixels;
    private int clearance;

    private OverlappingLettering(Bounds box, int width, int height) {
        this.box = box;
        this.width = width;
        pixels = new byte[width * height];
        clearance = box.bottom();
    }

    static OverlappingLettering detect(BufferedImage image, RasterPolygon polygon, int span) {
        var b = polygon.bounds();
        int w = b.right() - b.left(), h = b.bottom() - b.top();
        if (span <= 0 || w < h || h < 2 * MARGIN || (long) (w + 2) * (h + MARGIN + 2) > MAX_AREA
            || b.left() < 1 || b.top() < 1 || b.right() >= image.getWidth()
            || b.bottom() + MARGIN >= image.getHeight()) return null;
        if (!polygon.contains(b.left(), b.top()) || !polygon.contains(b.right() - 1, b.top())
            || !polygon.contains(b.left(), b.bottom() - 1) || !polygon.contains(b.right() - 1, b.bottom() - 1)) return null;

        // One read-only perimeter pixel detects strokes continuing past the bounded search.
        var mask = new OverlappingLettering(b, w + 2, h + MARGIN + 2);
        return mask.read(image) && mask.separate(span) ? mask : null;
    }

    private boolean read(BufferedImage image) {
        int white = 0;
        for (int i = 0; i < pixels.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            int rgb = image.getRGB(x(i), y(i)), gray = rgb & 255;
            if (rgb >>> 24 != 255 || gray != (rgb >> 8 & 255) || gray != (rgb >> 16 & 255)) return false;
            if (gray == 255) white++;
            // At half coverage diagonal antialiasing can join a descender to the next line.
            if (gray < 128) pixels[i] = CORE;
        }
        return white * 2 > pixels.length;
    }

    private boolean separate(int span) {
        int[] queue = new int[pixels.length];
        int[] steps = {-1, 1, -width, width};
        int middle = (box.top() + box.bottom()) / 2;
        int bodies = 0, left = box.right(), right = box.left();
        boolean crossing = false;
        // Row-major traversal means the seed is always on the component's uppermost row.
        // Four neighbours keep a diagonal contact from merging separate ink cores.
        for (int start = width + 1; y(start) < box.bottom(); start++) {
            if (start % width == 0) CleanBoxPainter.checkInterrupted();
            if (pixels[start] != CORE || x(start) < box.left() || x(start) >= box.right()) continue;
            int count = 1, inside = 0;
            int minX = x(start), maxX = minX, top = y(start), bottom = top;
            boolean exits = false;
            pixels[start] = VISITED;
            queue[0] = start;
            for (int k = 0; k < count; k++) {
                int i = queue[k];
                minX = Math.min(minX, x(i));
                maxX = Math.max(maxX, x(i));
                bottom = Math.max(bottom, y(i));
                if (y(i) < box.bottom()) inside++;
                for (int step : steps) {
                    int next = i + step;
                    if (pixels[next] != CORE) continue;
                    if (perimeter(next)) { exits = true; continue; }
                    pixels[next] = VISITED;
                    queue[count++] = next;
                }
            }
            // Only the upper band may supply glyphs. A line reaching the window edge
            // there could be hair, a balloon border or part of a neighbouring label.
            boolean glyph = top < middle;
            if (glyph) {
                if (exits || inside < StrayLetters.MIN_INSIDE * count || maxX - minX + 1 > span
                    || bottom - top + 1 > span) return false;
                if (count >= StrayLetters.MIN_PIXELS) bodies++;
                left = Math.min(left, minX);
                right = Math.max(right, maxX);
            } else {
                // A detached glyph below the first row is ambiguous. Never leave a partial translation.
                if (!exits && inside == count && count >= StrayLetters.MIN_PIXELS) return false;
                crossing |= exits;
                clearance = Math.min(clearance, top);
            }
            for (int k = 0; k < count; k++) pixels[queue[k]] = glyph ? LETTER : ART;
        }
        // Require a row spanning most of the box, not a couple of isolated details on a face.
        return crossing && bodies >= 2 && (right - left + 1) * 3 >= (box.right() - box.left()) * 2;
    }

    int rowHeight() { return clearance - box.top(); }

    boolean letter(int x, int y) {
        return x >= 0 && x < box.right() - box.left() && y >= 0 && y < box.bottom() - box.top()
            && pixels[(y + 1) * width + x + 1] == LETTER;
    }

    Bounds room() {
        return new Bounds(box.left(), box.top(), box.right(), clearance - 2);
    }

    void erase(BufferedImage image) {
        for (int i = width; i < pixels.length - width; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            if (perimeter(i)) continue;
            if (pixels[i] == LETTER || pixels[i] == PAPER && near(i, LETTER) && !near(i, ART) && !near(i, CORE))
                image.setRGB(x(i), y(i), 0xffffffff);
        }
    }

    private boolean near(int i, byte kind) {
        for (int row = i - width; row <= i + width; row += width)
            for (int j = row - 1; j <= row + 1; j++) if (pixels[j] == kind) return true;
        return false;
    }

    private boolean perimeter(int i) {
        return i < width || i >= pixels.length - width || i % width == 0 || i % width == width - 1;
    }

    private int x(int i) { return box.left() - 1 + i % width; }
    private int y(int i) { return box.top() - 1 + i / width; }
}
