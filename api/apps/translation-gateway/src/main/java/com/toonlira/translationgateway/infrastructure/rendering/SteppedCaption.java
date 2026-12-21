package com.toonlira.translationgateway.infrastructure.rendering;

import java.awt.image.BufferedImage;

/** A ruled caption with a lower-right cutout. Only the shared width of both rows is safe for layout. */
record SteppedCaption(RasterPolygon.Bounds room, int stepY, int paper) {
    private static final int SEARCH = CleanBoxPainter.HALO_PX;

    static SteppedCaption detect(BufferedImage image, CleanBoxPainter.CleanRegion region) {
        var b = region.polygon().bounds();
        int w = b.right() - b.left(), h = b.bottom() - b.top();
        if (region.limit() == null || h < 16 || w < 2 * h || (long) w * h > 256 * 256
            || b.left() < SEARCH || b.top() < SEARCH || b.right() + SEARCH > image.getWidth()
            || b.bottom() + SEARCH > image.getHeight()) return null;
        var colours = new int[w * h];
        int n = 0;
        for (int y = b.top(); y < b.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            var span = region.polygon().span(y);
            if (span == null || (y > b.top() && y < b.bottom() - 1 && span.end() - span.start() < w - 1)) return null;
            for (int x = b.left(); x < b.right(); x++) {
                int rgb = image.getRGB(x, y);
                if (rgb >>> 24 != 255) return null;
                if (CleanBoxPainter.luminance(rgb) >= 170) colours[n++] = rgb;
            }
        }
        if (n < w * h / 2) return null;
        int paper = CleanBoxPainter.median(colours, n);
        int threshold = CleanBoxPainter.luminance(paper) - 55;
        // Require long straight rules outside the OCR box on all four sides. The bottom
        // and right rules stop at the cutout, so check their uninterrupted portions.
        var rules = new Rules(image, threshold);
        if (!rules.horizontal(b.left(), b.right(), b.top() - SEARCH, b.top())
            || !rules.vertical(b.top(), b.bottom(), b.left() - SEARCH, b.left())
            || !rules.vertical(b.top(), b.top() + h / 3, b.right(), b.right() + SEARCH)
            || !rules.horizontal(b.left(), b.left() + w / 2, b.bottom(), b.bottom() + SEARCH)) return null;

        // Locate the elbow from two perpendicular runs reaching the edges. Keep a guard
        // for antialiasing and slight skew on the scan.
        for (int y = b.top() + h / 3; y <= b.top() + h * 2 / 3; y++) {
            if (!rules.horizontal(b.right() - w / 6, b.right(), y, y + 1)) continue;
            for (int x = b.left() + w / 2; x <= b.right() - w / 6; x++) {
                if (!rules.vertical(y + 1, b.bottom(), x, x + 1)) continue;
                int edge = x - 2, step = y - 1;
                if (!rules.horizontal(edge + 4, b.right(), y, y + 2)) continue;
                var room = new RasterPolygon.Bounds(b.left() + 1, b.top() + 1, edge, b.bottom() - 1);
                var caption = new SteppedCaption(room, step, paper);
                return caption.hasTextBands(image, b, threshold) ? caption : null;
            }
        }
        return null;
    }

    // Two bands of ink on one paper stock. A saturated illustration, a solid
    // patch, or a line crossing the caption is not a safe background.
    private boolean hasTextBands(BufferedImage image, RasterPolygon.Bounds box, int threshold) {
        int topInk = 0, bottomInk = 0;
        int height = room.bottom() - box.top();
        for (int y = box.top(); y < room.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            int right = y < stepY ? box.right() : room.right();
            int run = 0;
            for (int x = box.left(); x < right; x++) {
                int rgb = image.getRGB(x, y);
                int red = (rgb >> 16 & 255) - (paper >> 16 & 255);
                int green = (rgb >> 8 & 255) - (paper >> 8 & 255);
                int blue = (rgb & 255) - (paper & 255);
                if (Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue)) > 100) return false;
                if (CleanBoxPainter.luminance(rgb) >= threshold) { run = 0; continue; }
                if (++run >= height) return false;
                if (y < stepY) topInk++;
                else bottomInk++;
            }
        }
        return topInk >= box.right() - box.left() && bottomInk >= room.right() - box.left();
    }

    void erase(BufferedImage image, RasterPolygon polygon) {
        var box = polygon.bounds();
        for (int y = box.top(); y < room.bottom(); y++) {
            CleanBoxPainter.checkInterrupted();
            var span = polygon.span(y);
            int right = y < stepY ? span.end() : Math.min(span.end(), room.right());
            for (int x = span.start(); x < right; x++) {
                // Preserve the grain of the paper between the letters.
                if (CleanBoxPainter.luminance(image.getRGB(x, y)) < CleanBoxPainter.luminance(paper) - 20)
                    image.setRGB(x, y, paper);
            }
        }
    }

    private record Rules(BufferedImage image, int threshold) {
        boolean horizontal(int from, int to, int top, int bottom) {
            for (int y = top; y < bottom; y++) {
                int hits = 0;
                for (int x = from; x < to; x++) if (CleanBoxPainter.luminance(image.getRGB(x, y)) < threshold) hits++;
                if (hits >= .9 * (to - from)) return true;
            }
            return false;
        }

        boolean vertical(int from, int to, int left, int right) {
            for (int x = left; x < right; x++) {
                int hits = 0;
                for (int y = from; y < to; y++) if (CleanBoxPainter.luminance(image.getRGB(x, y)) < threshold) hits++;
                if (hits >= .9 * (to - from)) return true;
            }
            return false;
        }
    }
}
