package com.toonlira.translationgateway.infrastructure.rendering;

import com.toonlira.translationgateway.infrastructure.rendering.RasterPolygon.Bounds;
import java.awt.image.BufferedImage;

/** A white label bounded by a left upright, ink at its upper corners and a solid rule below. */
final class FramedHeading {
    private static final int MARGIN = IsolatedLettering.MARGIN;
    private static final int DARK = 150;
    private final Bounds room;
    private final Bounds area;
    private final boolean[] frame;

    private FramedHeading(Bounds room, Bounds area, boolean[] frame) {
        this.room = room;
        this.area = area;
        this.frame = frame;
    }

    static FramedHeading detect(BufferedImage image, RasterPolygon polygon) {
        var b = polygon.bounds();
        int w = b.right() - b.left(), h = b.bottom() - b.top();
        if (h < 16 || h > 96 || w < 3 * h || w > 512 || b.left() < h || b.right() + h > image.getWidth()
            || b.bottom() + 1 >= image.getHeight() || !polygon.contains(b.left(), b.top())
            || !polygon.contains(b.right() - 1, b.top()) || !polygon.contains(b.left(), b.bottom() - 1)
            || !polygon.contains(b.right() - 1, b.bottom() - 1)) return null;
        // The rule must continue outside the box on both sides and have a clean edge.
        int base = b.bottom();
        if (!rule(image, b, base, h) || !rule(image, b, base + 1, h)) return null;
        if (rule(image, b, base - 1, h)) base--;
        if (rule(image, b, base - 1, h) || !upright(image, b, base, h)) return null;

        var area = new Bounds(b.left() - MARGIN, b.top(), b.right() + MARGIN, base);
        int width = area.right() - area.left(), height = base - area.top();
        boolean[] ink = new boolean[width * height];
        int white = 0;
        for (int y = 0; y < height; y++) {
            CleanBoxPainter.checkInterrupted();
            for (int x = 0; x < width; x++) {
                int rgb = image.getRGB(area.left() + x, area.top() + y), gray = rgb & 255;
                if (rgb >>> 24 != 255 || gray != (rgb >> 8 & 255) || gray != (rgb >> 16 & 255)) return null;
                if (gray == 255) white++;
                ink[y * width + x] = gray != 255;
            }
        }
        if (white * 2 < ink.length) return null;
        // Trace the upper outline separately from the glyphs. The lower rule is excluded
        // from the search because the letters can touch it along their baseline.
        boolean[] frame = new boolean[ink.length];
        int[] queue = new int[ink.length];
        int count = 0, depth = 0;
        for (int x = 0; x < width; x++) {
            if (ink[x]) { queue[count++] = x; frame[x] = true; }
        }
        if (count == 0) return null;
        for (int i = 0; i < count; i++) {
            int x = queue[i] % width, y = queue[i] / width;
            if (y >= height / 3 || x >= width / 4 && x < width * 3 / 4) return null;
            depth = Math.max(depth, y);
            for (int row = Math.max(0, y - 1); row <= y + 1; row++) {
                for (int col = Math.max(0, x - 1); col <= Math.min(width - 1, x + 1); col++) {
                    int next = row * width + col;
                    if (ink[next] && !frame[next]) { frame[next] = true; queue[count++] = next; }
                }
            }
        }
        // A real upper corner connects the top to the left edge. A detached dot over
        // a glyph does not identify a frame. Preserve its entire antialiased outline.
        boolean corner = false;
        for (int y = 0; y <= depth; y++) corner |= frame[y * width];
        if (!corner) return null;
        int contacts = 0;
        for (int x = 0; x < width; x++) if (dark(image, area.left() + x, base - 1)) contacts++;
        if (contacts < MARGIN || contacts > width / 2) return null;
        for (int y = area.top(); y < base; y++) {
            int row = (y - area.top()) * width;
            if (!frame[row] && dark(image, area.left(), y) && dark(image, area.left() - 1, y)
                || !frame[row + width - 1] && dark(image, area.right() - 1, y) && dark(image, area.right(), y)) return null;
        }
        var room = new Bounds(b.left(), b.top() + depth + 2, b.right(), base - 1);
        return new FramedHeading(room, area, frame);
    }

    private static boolean rule(BufferedImage image, Bounds b, int y, int h) {
        for (int x = b.left() - h / 2; x < b.right() + h / 2; x++)
            if (!dark(image, x, y)) return false;
        return true;
    }

    private static boolean upright(BufferedImage image, Bounds b, int base, int h) {
        int previous = -1;
        for (int y = b.top() + h / 2; y < base; y++) {
            int x = b.left() - 1;
            while (x >= b.left() - h && !dark(image, x, y)) x--;
            if (x < b.left() - h || x > b.left() - MARGIN || previous >= 0 && Math.abs(previous - x) > 1) return false;
            previous = x;
        }
        return true;
    }

    private static boolean dark(BufferedImage image, int x, int y) {
        return CleanBoxPainter.luminance(image.getRGB(x, y)) < DARK;
    }

    Bounds room() { return room; }

    void erase(BufferedImage image) {
        int width = area.right() - area.left();
        for (int i = 0; i < frame.length; i++) {
            if (i % width == 0) CleanBoxPainter.checkInterrupted();
            if (frame[i]) continue;
            int x = area.left() + i % width, y = area.top() + i / width;
            image.setRGB(x, y, 0xffffffff);
        }
    }
}
