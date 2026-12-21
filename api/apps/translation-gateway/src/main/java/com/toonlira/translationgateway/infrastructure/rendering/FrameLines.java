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
        int from = box[axis] - EXTENSION, to = box[axis + 2] + EXTENSION;
        if (from < 0 || to > (vertical ? image.getHeight() : image.getWidth()) || to - from < MIN_RUN) return;
        int low = box[1 - axis], high = box[3 - axis];
        int edge = Math.min(20, (high - low) / 10);
        for (int offset = 0; offset < edge; offset++) {
            captureRule(image, vertical, from, to, low + offset, strips);
            captureRule(image, vertical, from, to, high - 1 - offset, strips);
        }
    }

    private static void captureRule(BufferedImage image, boolean vertical, int from, int to, int cross, List<Strip> strips) {
        if (cross < 6 || cross + 6 >= (vertical ? image.getWidth() : image.getHeight())) return;
        int paper = 0;
        boolean previous = true, next = true;
        for (int p = from; p < to; p++) {
            if (light(image, vertical, p, cross) >= 110) return;
            // Require a second continuous parallel row or column. A fine grid also crosses the box.
            previous &= light(image, vertical, p, cross - 1) < 110;
            next &= light(image, vertical, p, cross + 1) < 110;
            if (!previous && !next) return;
            if (light(image, vertical, p, cross - 6) > 200 && light(image, vertical, p, cross + 6) > 200) paper++;
        }
        if (paper * 4 < (to - from) * 3) return;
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
