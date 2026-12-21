package com.toonlira.translationgateway.infrastructure.rendering;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Panel rules crossing the entire cleanup box near an edge, with visible paper on both sides. */
record FrameLines(List<Strip> strips) {
    private static final int EXTENSION = 6;
    private static final int MIN_RUN = 80;

    record Strip(int x, int y, int width, int height, int[] pixels) { }

    static FrameLines capture(BufferedImage image, int[] box) {
        var strips = new ArrayList<Strip>();
        scan(image, box, false, strips);
        scan(image, box, true, strips);
        return new FrameLines(strips);
    }

    private static void scan(BufferedImage image, int[] box, boolean vertical, List<Strip> strips) {
        int axis = vertical ? 1 : 0;
        arch(image, box, vertical, axis, 1, strips);
        arch(image, box, vertical, axis, -1, strips);
        for (int dx : new int[]{1, -1}) for (int dy : new int[]{1, -1})
            corner(image, box, vertical, axis, dx, dy, strips);
        int from = box[axis] - EXTENSION, to = box[axis + 2] + EXTENSION;
        if (from < 0 || to > (vertical ? image.getHeight() : image.getWidth())) return;
        int low = box[1 - axis], high = box[3 - axis];
        int edge = Math.min(20, (high - low) / 10);
        for (int offset = 0; offset < edge; offset++) {
            captureRule(image, vertical, from, to, low + offset, strips);
            captureRule(image, vertical, from, to, high - 1 - offset, strips);
        }
    }

    /** A shallow arc enters and leaves through the same edge. Each bit is one pixel of depth. */
    private static void arch(BufferedImage image, int[] box, boolean vertical, int axis, int direction,
                             List<Strip> strips) {
        int start = box[axis], end = box[axis + 2];
        int border = direction > 0 ? box[1 - axis] : box[3 - axis] - 1;
        int outside = border - 3 * direction;
        int depth = Math.min(14, (box[3 - axis] - box[1 - axis]) / 4);
        int crossLimit = vertical ? image.getWidth() : image.getHeight();
        if (end - start < MIN_RUN || start < 0 || end > (vertical ? image.getHeight() : image.getWidth())
                || depth < 8 || outside < 0 || outside >= crossLimit) return;
        int[] ink = new int[end - start];
        for (int i = 0; i < ink.length; i++) {
            // Ignore detached ink deeper in the box after three clear pixels.
            int gap = 0;
            for (int d = 0; d < depth + 3; d++) {
                if (light(image, vertical, start + i, outside + direction * d) < 128) {
                    ink[i] |= 1 << d;
                    gap = 0;
                } else if (ink[i] != 0 && ++gap == 3) break;
            }
        }
        for (int i = 1; i + MIN_RUN < ink.length; i++) {
            if ((ink[i] & 1) == 0 || (ink[i - 1] & 1) != 0) continue;
            int last = traceArch(ink, i, depth);
            if (last < 0) continue;
            for (; i <= last; i++) {
                int lo = Integer.numberOfTrailingZeros(ink[i]), hi = 31 - Integer.numberOfLeadingZeros(ink[i]);
                if (hi < 3) continue;
                lo = Math.max(3, lo);
                int cross = direction > 0 ? outside + lo : outside - hi;
                int x = vertical ? cross : start + i, y = vertical ? start + i : cross;
                int w = vertical ? hi - lo + 1 : 1, h = vertical ? 1 : hi - lo + 1;
                strips.add(new Strip(x, y, w, h, image.getRGB(x, y, w, h, null, 0, w)));
            }
        }
    }

    private static int traceArch(int[] ink, int first, int depth) {
        int previous = 0, area = 0, peak = 0, contacts = 0;
        for (int i = first; i < ink.length - 1; i++) {
            int column = ink[i];
            if (column == 0 || column >= (1 << (depth + 2))) return -1;
            int band = column >>> Integer.numberOfTrailingZeros(column);
            if ((band & (band + 1)) != 0) return -1; // branch or neighbouring lettering
            if ((column & 1) != 0 && (previous & 1) == 0) contacts++;
            if (contacts > 2 || contacts == 2 && (column & 1) == 0) return -1;
            area += Integer.bitCount(column);
            peak = Math.max(peak, 32 - Integer.numberOfLeadingZeros(column));
            int adjacent = column | column << 1 | column >>> 1;
            if (i == first && (ink[i - 1] & adjacent) != 0) return -1;
            if ((ink[i + 1] & adjacent) == 0) {
                int length = i - first + 1;
                return contacts == 2 && length >= MIN_RUN && peak >= 8
                    && area >= 2 * length && area <= 5 * length ? i : -1;
            }
            previous = column;
        }
        return -1;
    }

    /** Follow a thin stroke from outside one side of the box to outside an adjacent side. */
    private static void corner(BufferedImage image, int[] box, boolean vertical, int axis, int dx, int dy,
                               List<Strip> strips) {
        int x = dx > 0 ? box[axis] : box[axis + 2] - 1;
        int y = dy > 0 ? box[1 - axis] : box[3 - axis] - 1;
        int reach = Math.min(64, (box[axis + 2] - box[axis] - 8) / 2);
        int depth = Math.min(50, (box[3 - axis] - box[1 - axis] - 8) / 2);
        int width = vertical ? image.getHeight() : image.getWidth();
        int height = vertical ? image.getWidth() : image.getHeight();
        if (reach < 17 || depth < 10 || x - dx * EXTENSION < 0 || x - dx * EXTENSION >= width
                || y - dy * 12 < 0 || y - dy * 12 >= height) return;
        var path = new ArrayList<Strip>();
        int low = 0, high = 0;
        for (int step = -EXTENSION; step < reach; step++) {
            int along = x + dx * step;
            int start = 0, end = 0;
            for (int i = -12; i < depth;) {
                if (light(image, vertical, along, y + dy * i) >= 128) { i++; continue; }
                int first = i++;
                while (i < depth && light(image, vertical, along, y + dy * i) < 128) i++;
                if (i - first < 2 || i - first > 6 || first < -10 || i + 1 >= depth
                        || light(image, vertical, along, y + dy * (first - 2)) <= 180
                        || light(image, vertical, along, y + dy * (i + 1)) <= 180) continue;
                if (path.isEmpty() ? first < 6 : Math.abs(first - low) > 2 || Math.abs(i - high) > 2
                        || Math.abs(first + i - low - high) > 3) continue;
                if (end != 0 || start != 0) return;
                start = first;
                end = i;
                if (path.isEmpty()) break;
            }
            if (start == end) return;
            low = start;
            high = end;
            int cross = dy > 0 ? y + low : y - high + 1;
            int px = vertical ? cross : along, py = vertical ? along : cross;
            int w = vertical ? high - low : 1, h = vertical ? 1 : high - low;
            path.add(new Strip(px, py, w, h, image.getRGB(px, py, w, h, null, 0, w)));
            if (low <= -4) {
                if (step >= 16) strips.addAll(path);
                return;
            }
        }
    }

    private static void captureRule(BufferedImage image, boolean vertical, int from, int to, int cross, List<Strip> strips) {
        if (cross < 6 || cross + 6 >= (vertical ? image.getWidth() : image.getHeight())) return;
        // Small OCR boxes can cross long rules. Extend only the evidence window, never the restored strip.
        int extra = Math.max(0, MIN_RUN - (to - from));
        int first = from - extra / 2, limit = to + extra - extra / 2;
        if (first < 0 || limit > (vertical ? image.getHeight() : image.getWidth())) return;
        int paper = 0;
        boolean previous = true, next = true;
        for (int p = first; p < limit; p++) {
            if (light(image, vertical, p, cross) >= 110) return;
            // Require a second continuous parallel row or column. A fine grid also crosses the box.
            previous &= light(image, vertical, p, cross - 1) < 110;
            next &= light(image, vertical, p, cross + 1) < 110;
            if (!previous && !next) return;
            if (light(image, vertical, p, cross - 6) > 200 && light(image, vertical, p, cross + 6) > 200) paper++;
        }
        if (paper * 4 < (limit - first) * 3) return;
        int x = vertical ? cross : from, y = vertical ? from : cross;
        int w = vertical ? 1 : to - from, h = vertical ? to - from : 1;
        strips.add(new Strip(x, y, w, h, image.getRGB(x, y, w, h, null, 0, w)));
    }

    private static int light(BufferedImage image, boolean vertical, int p, int cross) {
        int rgb = vertical ? image.getRGB(cross, p) : image.getRGB(p, cross);
        return (77 * (rgb >> 16 & 255) + 150 * (rgb >> 8 & 255) + 29 * (rgb & 255)) >> 8;
    }

    void restore(BufferedImage image) {
        for (var s : strips) image.setRGB(s.x, s.y, s.width, s.height, s.pixels, 0, s.width);
    }
}
