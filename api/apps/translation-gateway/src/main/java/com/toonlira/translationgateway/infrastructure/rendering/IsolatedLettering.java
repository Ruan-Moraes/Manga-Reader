package com.toonlira.translationgateway.infrastructure.rendering;

import java.awt.image.BufferedImage;

/** Dark lettering on light, nonuniform paper. Validate every stroke before touching the raster. */
final class IsolatedLettering {
    // In the outlined and watercolour samples the dark edges reach 115 and the lightest
    // backgrounds have all channels above 150. Use the brightest channel to exclude saturated art.
    private static final int DARK_LIMIT = 150;
    // A pixel of slack for rounded OCR corners, then the antialiased edge. No whole-page flood fill.
    static final int MARGIN = StrayLetters.FRINGE_PX + 2;
    // Limit the temporary masks and queues to one small label, regardless of page dimensions.
    private static final int MAX_AREA = 256 * 256;
    private static final int MIN_COMPONENTS = 2;

    private IsolatedLettering() { }

    static boolean erase(BufferedImage image, CleanBoxPainter.CleanRegion region) {
        var polygon = region.polygon();
        var box = polygon.bounds();
        int left = box.left() - MARGIN, top = box.top() - MARGIN;
        int width = box.right() - left + MARGIN, height = box.bottom() - top + MARGIN;
        if ((long) width * height > MAX_AREA || left < 0 || top < 0
            || left + width > image.getWidth() || top + height > image.getHeight()) return false;
        int span = StrayLetters.reach(region);
        if (span == 0) return false;
        var ink = new boolean[width * height];
        var paper = new int[ink.length];
        int samples = 0, dark = 0, black = 0;
        for (int y = 0; y < height; y++) {
            CleanBoxPainter.checkInterrupted();
            for (int x = 0; x < width; x++) {
                int rgb = image.getRGB(left + x, top + y);
                int brightest = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
                ink[y * width + x] = brightest < DARK_LIMIT;
                if (!polygon.contains(left + x, top + y)) continue;
                if (rgb >>> 24 != 255) return false;
                if (brightest >= DARK_LIMIT) paper[samples++] = rgb;
                else {
                    dark++;
                    if (brightest <= CleanBoxPainter.BACKGROUND_DISTANCE) black++;
                }
            }
        }

        // Solid black cores must dominate the ink, and light paper must dominate the polygon.
        if (samples <= dark || black * 2 < dark) return false;
        // The outer ring belongs to the illustration. Sample between strokes to preserve white outlines.
        int fill = CleanBoxPainter.median(paper, samples);
        if (Math.min(fill >> 16 & 255, Math.min(fill >> 8 & 255, fill & 255)) < DARK_LIMIT) return false;
        return new Window(left, top, width, height, ink).eraseStrokes(image, polygon, span, fill);
    }

    private record Window(int left, int top, int width, int height, boolean[] ink) {
        boolean eraseStrokes(BufferedImage image, RasterPolygon polygon, int span, int fill) {
            var seen = new boolean[ink.length];
            var strokes = new int[ink.length];
            int count = 0;
            int components = 0;
            for (int start = 0; start < ink.length; start++) {
                if (start % width == 0) CleanBoxPainter.checkInterrupted();
                if (!ink[start] || seen[start] || !polygon.contains(left + start % width, top + start / width)) continue;
                int first = count;
                strokes[count++] = start;
                seen[start] = true;
                int minX = width, minY = height, maxX = 0, maxY = 0, inside = 0;
                for (int i = first; i < count; i++) {
                    int index = strokes[i], x = index % width, y = index / width;
                    if (x < StrayLetters.FRINGE_PX || y < StrayLetters.FRINGE_PX
                        || x >= width - StrayLetters.FRINGE_PX || y >= height - StrayLetters.FRINGE_PX) return false;
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    if (maxX - minX + 1 > span || maxY - minY + 1 > span) return false;
                    if (polygon.contains(left + x, top + y)) inside++;
                    for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                        int next = index + dy * width + dx;
                        if (ink[next] && !seen[next]) {
                            seen[next] = true;
                            strokes[count++] = next;
                        }
                    }
                }
                int size = count - first;
                // Allow one pixel of rounding for a dot or accent at the polygon edge.
                if (size - inside > 1 && inside < StrayLetters.MIN_INSIDE * size) return false;
                if (size >= StrayLetters.MIN_PIXELS) components++;
            }
            if (components < MIN_COMPONENTS) return false;
            fillStrokes(image, fill, strokes, count, seen);
            return true;
        }

        private void fillStrokes(BufferedImage image, int fill, int[] strokes, int count, boolean[] seen) {
            // Keep the white keyline. Coloured paper also needs the JPEG fringe cleaned.
            int fringe = CleanBoxPainter.distance(fill, 0xffffffff) <= CleanBoxPainter.BACKGROUND_DISTANCE
                ? 1 : StrayLetters.FRINGE_PX;
            for (int i = 0; i < count; i++) {
                CleanBoxPainter.checkInterrupted();
                int x = strokes[i] % width, y = strokes[i] / width;
                for (int dy = -fringe; dy <= fringe; dy++) for (int dx = -fringe; dx <= fringe; dx++) {
                    int index = strokes[i] + dy * width + dx;
                    if (ink[index] && !seen[index]) continue;
                    if (!seen[index] && Math.max(Math.abs(dx), Math.abs(dy)) > 1
                        && CleanBoxPainter.distance(image.getRGB(left + x + dx, top + y + dy), fill) <= CleanBoxPainter.BACKGROUND_DISTANCE) continue;
                    if (image.getRGB(left + x + dx, top + y + dy) >>> 24 == 255)
                        image.setRGB(left + x + dx, top + y + dy, fill);
                }
            }
        }
    }
}
