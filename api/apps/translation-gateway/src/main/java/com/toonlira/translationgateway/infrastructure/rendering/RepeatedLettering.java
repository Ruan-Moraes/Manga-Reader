package com.toonlira.translationgateway.infrastructure.rendering;

import com.toonlira.translationgateway.infrastructure.rendering.RasterPolygon.Bounds;
import java.awt.image.BufferedImage;

/** A staggered repeat below a free label, touching a descending illustration contour. */
final class RepeatedLettering {
    private final int left, top, width, height;
    private final boolean[] ink;
    private final int[] protectedEnd;

    private RepeatedLettering(Bounds area, int top) {
        left = area.left();
        this.top = top;
        width = area.right() - left;
        height = area.bottom() - top;
        ink = new boolean[width * height];
        protectedEnd = new int[height];
    }

    static Bounds window(Bounds box, int rowHeight) {
        return new Bounds(box.left(), box.top(), box.right() + rowHeight / 2,
            box.top() + 2 * rowHeight + rowHeight / 5);
    }

    // The first row has already been erased successfully. Do not change any more
    // pixels until the contour, repeat and open paper on the far sides are verified.
    static void erase(BufferedImage image, OverlappingLettering row, Bounds area) {
        int pitch = row.rowHeight();
        int top = area.top() + pitch;
        if (pitch < 16 || pitch > 80 || area.right() > image.getWidth() || area.bottom() > image.getHeight()
            || area.right() - area.left() < pitch * 2 || area.right() - area.left() > pitch * 3) return;
        var mask = new RepeatedLettering(area, top);
        if (mask.read(image) && mask.trace(pitch) && mask.matches(row, pitch)) mask.clear(image);
    }

    private boolean read(BufferedImage image) {
        int white = 0;
        for (int i = 0; i < ink.length; i++) {
            int rgb = image.getRGB(left + i % width, top + i / width);
            int gray = rgb & 255;
            if (rgb >>> 24 != 255 || gray != (rgb >> 8 & 255) || gray != (rgb >> 16 & 255)) return false;
            if (gray == 255) white++;
            ink[i] = gray < 128;
        }
        return white * 3 >= ink.length * 2;
    }

    // Follow the left edge of a line arriving from the left, through its contact
    // with the repeated glyph. Reserve at least its pre-contact width plus a fringe.
    private boolean trace(int pitch) {
        int x = pitch / 2, y = 0;
        while (y < height && !ink[y * width + x]) y++;
        if (y < pitch / 4 || y > pitch * 3 / 4) return false;
        int start = y;
        int thickness = pitch;
        for (; y < height; y++) {
            int l = x;
            while (l < width && !ink[y * width + l]) l++;
            if (l >= width || l - x > pitch / 6) return false;
            while (l > 0 && ink[y * width + l - 1]) l--;
            if (l == 0 || (y == start ? l < pitch / 4 : l < x - 2) || l > width / 2) return false;
            int r = l;
            while (r < width && ink[y * width + r]) r++;
            if (r - l > pitch / 3) return false;
            thickness = Math.min(thickness, r - l);
            protectedEnd[y] = l + thickness + 1;
            x = l;
        }
        if (thickness < 2 || x < pitch || x - pitch / 2 < (height - start) / 2) return false;
        for (int i = 0; i < start; i++) protectedEnd[i] = pitch / 2;
        return true;
    }

    private boolean matches(OverlappingLettering row, int pitch) {
        int first = width, last = 0, count = 0;
        int[] columns = new int[width];
        for (int y = 0; y < height; y++) {
            for (int x = protectedEnd[y]; x < width; x++) {
                if (!ink[y * width + x]) continue;
                if (x >= width - 2 || y >= height - 2 || x < pitch * 3 / 4) return false;
                first = Math.min(first, x);
                last = Math.max(last, x);
                count++;
                columns[x]++;
            }
        }
        if (last - first < pitch || count < pitch * pitch / 4) return false;
        // Two distinct bodies, separated by paper. Reject stray accents or a
        // continuous drawing extending across the proposed second row.
        int gap = first;
        while (gap <= last && columns[gap] > 0) gap++;
        if (gap - first < pitch / 2 || gap - first > pitch) return false;
        int second = gap;
        while (second <= last && columns[second] == 0) second++;
        if (last - second + 1 < pitch / 3 || last - second + 1 > pitch) return false;
        int trailing = 0;
        for (int x = second; x <= last; x++) {
            if (columns[x] == 0) return false;
            trailing += columns[x];
        }
        if (trailing < count / 6 || trailing > count / 2) return false;
        // Compare the leading glyph of the two lines under translation. A contour
        // alone or an unrelated second line must not authorize an erase.
        int reference = 0, origin = width;
        for (int y = 0; y < pitch; y++) for (int x = 0; x < pitch; x++) {
            if (!row.letter(x, y)) continue;
            origin = Math.min(origin, x);
            reference++;
        }
        if (reference < pitch * pitch / 4 || count > reference * 2) return false;
        int dx = first - origin;
        if (dx < pitch / 3 || dx >= pitch) return false;
        int overlap = 0;
        for (int y = 0; y < pitch; y++) for (int x = 0; x < pitch; x++) {
            if (x + dx < gap && row.letter(x, y) && x + dx >= protectedEnd[y] && ink[y * width + x + dx]) overlap++;
        }
        // Dice similarity includes unmatched strokes on both rows.
        return 2.0 * overlap / (reference + count - trailing) >= .60;
    }

    private void clear(BufferedImage image) {
        for (int y = 0; y < height; y++) for (int x = protectedEnd[y]; x < width; x++) {
            if (!ink[y * width + x]) continue;
            for (int v = Math.max(0, y - 1); v <= y + 1; v++)
                for (int u = Math.max(protectedEnd[v], x - 1); u <= x + 1; u++)
                    image.setRGB(left + u, top + v, 0xffffffff);
        }
    }
}
